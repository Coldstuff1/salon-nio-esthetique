package ca.nio.backend.services;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ca.nio.backend.model.Booking;
import ca.nio.backend.model.BookingCancelled;
import ca.nio.backend.model.BookingProductLine;
import ca.nio.backend.model.BookingReserved;
import ca.nio.backend.model.BookingStatus;
import ca.nio.backend.model.CancelledBy;
import ca.nio.backend.model.Customer;
import ca.nio.backend.model.Employee;
import ca.nio.backend.repositories.BookingRepository;
import ca.nio.backend.repositories.CustomerRepository;
import ca.nio.backend.repositories.EmployeeRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class BookingService {

    /** Longest period a schedule or booking list can cover in one request. */
    static final Duration MAX_RANGE = Duration.ofDays(366);

    private final BookingRepository bookings;
    private final EmployeeRepository employees;
    private final CustomerRepository customers;
    private final CustomerService customerService;
    private final PriceCalculator priceCalculator;
    private final AvailabilityService availability;
    private final ApplicationEventPublisher events;
    private final SalonProperties salon;

    /** How many days ahead clients can book the employee: their own limit, else the salon's default. */
    public long bookingHorizonDays(Employee employee) {
        Integer own = employee.getBookingHorizonDays();
        return own != null ? own : defaultBookingHorizonDays();
    }

    public long defaultBookingHorizonDays() {
        return salon.bookingHorizon().toDays();
    }

    @Transactional(readOnly = true)
    public Quote quote(UUID employeeId, List<UUID> serviceIds, List<ProductSelection> products) {
        return priceCalculator.quote(activeEmployee(employeeId), serviceIds, products);
    }

    @Transactional(readOnly = true)
    public List<Instant> freeSlots(UUID employeeId, LocalDate date, List<UUID> serviceIds) {
        Employee employee = activeEmployee(employeeId);
        Instant now = Instant.now();
        Instant earliest = now.plus(Duration.ofHours(employee.getBookingNoticeHours()));
        Instant horizon = now.plus(Duration.ofDays(bookingHorizonDays(employee)));
        return openSlots(employee, date, serviceIds, cooldown(employee), false).stream()
                .filter(slot -> !slot.isBefore(earliest) && !slot.isAfter(horizon))
                .toList();
    }

    /**
     * The employee's openings for their own use, days off included, whatever notice, horizon and cooldown they set
     * for clients.
     */
    @Transactional(readOnly = true)
    public List<Instant> staffSlots(UUID employeeId, LocalDate date, List<UUID> serviceIds) {
        return openSlots(activeEmployee(employeeId), date, serviceIds, Duration.ZERO, true);
    }

    private List<Instant> openSlots(Employee employee, LocalDate date, List<UUID> serviceIds,
                                    Duration cooldown, boolean includeDaysOff) {
        Quote quote = priceCalculator.quote(employee, serviceIds, List.of());
        if (availability.fullOn(employee, date, serviceIds).isPresent()) {
            return List.of();
        }
        return availability.freeSlots(employee, date, quote.totalDurationMinutes(), cooldown, includeDaysOff);
    }

    private static Duration cooldown(Employee employee) {
        return Duration.ofMinutes(employee.getBookingCooldownMinutes());
    }

    /**
     * A client books for themselves. They can only hold a few upcoming bookings, between the employee's minimum
     * notice and booking horizon; two simultaneous requests can overshoot that cap by one, which is fine. The
     * employee's cooldown must fit between this booking and others.
     */
    @Transactional
    public Booking reserve(UUID customerId, ReserveCommand command) {
        Employee employee = activeEmployee(command.employeeId());
        requireFuture(command.startsAt());
        int noticeHours = employee.getBookingNoticeHours();
        if (command.startsAt().isBefore(Instant.now().plus(Duration.ofHours(noticeHours)))) {
            throw new InvalidRequestException(ErrorCode.TOO_SOON, "Bookings need at least "
                    + noticeHours + " hours' notice", Map.of("hours", noticeHours));
        }
        long horizonDays = bookingHorizonDays(employee);
        if (command.startsAt().isAfter(Instant.now().plus(Duration.ofDays(horizonDays)))) {
            throw new InvalidRequestException(ErrorCode.TOO_FAR_AHEAD, "Bookings open "
                    + horizonDays + " days ahead", Map.of("days", horizonDays));
        }
        if (bookings.countByCustomerIdAndStatusAndStartsAtAfter(customerId, BookingStatus.RESERVED, Instant.now())
                >= salon.maxUpcomingBookings()) {
            throw new ConflictException(ErrorCode.TOO_MANY_BOOKINGS, "Clients can hold at most "
                    + salon.maxUpcomingBookings() + " upcoming bookings", Map.of("max", salon.maxUpcomingBookings()));
        }
        return book(employee, customerId, command, customerId, cooldown(employee), false);
    }

    /**
     * An employee books their own time for a customer, e.g. over the phone: someone on file, or someone new, who
     * is only kept if the booking goes through. The limits on what clients can book don't apply, and employees can
     * book into their days off.
     */
    @Transactional
    public Booking reserveForCustomer(@Nullable UUID customerId, @Nullable NewCustomer newCustomer,
                                      ReserveCommand command) {
        if ((customerId == null) == (newCustomer == null)) {
            throw new InvalidRequestException(ErrorCode.INVALID_REQUEST,
                    "Give either an existing customer or a new one");
        }
        Employee employee = activeEmployee(command.employeeId());
        requireFuture(command.startsAt());
        Customer customer = customerId == null ? customerService.enter(employee.getId(), newCustomer)
                : customers.findById(customerId).orElseThrow(() -> new NotFoundException(
                        ErrorCode.CUSTOMER_NOT_FOUND, "Customer " + customerId + " not found"));
        return book(employee, customer.getId(), command, employee.getId(), Duration.ZERO, true);
    }

    /**
     * Books the slot and holds product stock. The {@code booking_no_overlap} constraint is the final guard
     * against two concurrent reservations of the same time. It doesn't know about cooldowns or daily limits, so
     * for those, touching the employee locks their row until commit before other bookings are looked at: a
     * concurrent reservation waits and then sees this one. Staff bookings lock too, though they can ignore the
     * cooldown, because clients' bookings have to see them.
     *
     * @param cooldown       the time to leave free between this booking and others
     * @param includeDaysOff whether the booking may fall on the employee's days off
     */
    private Booking book(Employee employee, UUID customerId, ReserveCommand command, UUID bookedBy,
                         Duration cooldown, boolean includeDaysOff) {
        Quote quote = priceCalculator.quote(employee, command.serviceIds(), command.products());
        Instant startsAt = command.startsAt();
        Instant endsAt = startsAt.plus(Duration.ofMinutes(quote.totalDurationMinutes()));

        if (!availability.isWithinWorkingHours(employee, startsAt, endsAt, includeDaysOff)) {
            throw new ConflictException(ErrorCode.OUTSIDE_WORKING_HOURS, "Employee isn't working at that time");
        }
        boolean limited = quote.services().stream().anyMatch(line -> employee.serviceOffering(line.serviceTypeId())
                .filter(o -> o.dailyLimit() != null).isPresent());
        if (limited || !quote.products().isEmpty() || employee.getBookingCooldownMinutes() > 0) {
            employees.touch(employee.getId());
        }
        if (!availability.isFree(employee, startsAt, endsAt, cooldown)) {
            throw new ConflictException(ErrorCode.SLOT_TAKEN, "That time slot is already booked");
        }
        if (limited) {
            LocalDate day = startsAt.atZone(salon.zone()).toLocalDate();
            availability.fullOn(employee, day, command.serviceIds()).ifPresent(full -> {
                String name = quote.services().stream()
                        .filter(line -> line.serviceTypeId().equals(full.serviceTypeId()))
                        .findFirst().orElseThrow().nameSnapshot().en();
                throw new ConflictException(ErrorCode.DAILY_LIMIT_REACHED, name + " is fully booked that day",
                        Map.of("service", name));
            });
        }
        for (BookingProductLine line : quote.products()) {
            if (employees.reserveStock(employee.getId(), line.productId(), line.quantity()) == 0) {
                throw new ConflictException(ErrorCode.OUT_OF_STOCK, "Not enough stock for " + line.nameSnapshot().en(),
                        Map.of("product", line.nameSnapshot().en()));
            }
        }

        Booking booking = bookings.save(new Booking(customerId, employee.getId(), startsAt, endsAt,
                quote.services(), new HashSet<>(quote.products()), command.notes()));
        events.publishEvent(new BookingReserved(booking.getId(), customerId, employee.getId(), startsAt,
                bookedBy));
        return booking;
    }

    /**
     * Cancels a reserved booking and returns its products to stock. Customers can cancel their own bookings
     * before they start; the assigned employee (while still active) and admins can cancel any time.
     *
     * @param reason why, for the other side to read; blank counts as none
     */
    @Transactional
    public Booking cancel(UUID bookingId, UUID actorId, boolean admin, @Nullable String reason) {
        Booking booking = bookings.findById(bookingId)
                .filter(b -> admin || b.getEmployeeId().equals(actorId) || b.getCustomerId().equals(actorId))
                .orElseThrow(() -> new NotFoundException(ErrorCode.BOOKING_NOT_FOUND, "Booking " + bookingId + " not found"));
        boolean byCustomer = !admin && booking.getCustomerId().equals(actorId)
                && !booking.getEmployeeId().equals(actorId);
        if (byCustomer && !booking.getStartsAt().isAfter(Instant.now())) {
            throw new ConflictException(ErrorCode.CANCEL_AFTER_START, "Bookings can't be cancelled after they start");
        }
        if (!admin && !byCustomer && employees.findById(actorId).filter(Employee::isActive).isEmpty()) {
            throw new ForbiddenException(ErrorCode.EMPLOYEE_INACTIVE, "Employee " + actorId + " is deactivated");
        }
        transition(booking, BookingStatus.CANCELLED);
        booking.setCancelledBy(booking.getCustomerId().equals(actorId) ? CancelledBy.CUSTOMER : CancelledBy.SALON);
        booking.setCancellationReason(reason == null || reason.isBlank() ? null : reason.strip());
        booking.getProducts().forEach(line ->
                employees.releaseStock(booking.getEmployeeId(), line.productId(), line.quantity()));
        if (!booking.getProducts().isEmpty()) {
            employees.touch(booking.getEmployeeId());
        }
        Booking saved = bookings.save(booking);
        events.publishEvent(new BookingCancelled(saved.getId(), saved.getCustomerId(), saved.getEmployeeId(),
                saved.getStartsAt(), actorId));
        return saved;
    }

    /** Marks the employee's own booking as completed or no-show. */
    @Transactional
    public Booking close(UUID bookingId, UUID employeeId, BookingStatus outcome) {
        if (outcome != BookingStatus.COMPLETED && outcome != BookingStatus.NO_SHOW) {
            throw new InvalidRequestException(ErrorCode.INVALID_OUTCOME, "Outcome must be COMPLETED or NO_SHOW");
        }
        Booking booking = bookings.findById(bookingId)
                .filter(b -> b.getEmployeeId().equals(employeeId))
                .orElseThrow(() -> new NotFoundException(ErrorCode.BOOKING_NOT_FOUND, "Booking " + bookingId + " not found"));
        transition(booking, outcome);
        return bookings.save(booking);
    }

    @Transactional(readOnly = true)
    public List<Booking> customerBookings(UUID customerId) {
        return bookings.findByCustomerIdOrderByStartsAtDesc(customerId);
    }

    @Transactional(readOnly = true)
    public List<Booking> schedule(UUID employeeId, Instant from, Instant to) {
        requireRange(from, to);
        return bookings.findByEmployeeIdAndStartsAtBeforeAndEndsAtAfterOrderByStartsAt(employeeId, to, from);
    }

    /** Every booking overlapping {@code [from, to)}, optionally for one employee. */
    @Transactional(readOnly = true)
    public List<Booking> allBookings(Instant from, Instant to, @Nullable UUID employeeId) {
        if (employeeId != null) {
            return schedule(employeeId, from, to);
        }
        requireRange(from, to);
        return bookings.findByStartsAtBeforeAndEndsAtAfterOrderByStartsAt(to, from);
    }

    private Employee activeEmployee(UUID employeeId) {
        return employees.findById(employeeId)
                .filter(Employee::isActive)
                .orElseThrow(() -> new NotFoundException(ErrorCode.EMPLOYEE_NOT_FOUND, "Employee " + employeeId + " not found"));
    }

    private static void requireFuture(@Nullable Instant startsAt) {
        if (startsAt == null || !startsAt.isAfter(Instant.now())) {
            throw new InvalidRequestException(ErrorCode.START_IN_PAST, "Start time must be in the future");
        }
    }

    private static void requireRange(Instant from, Instant to) {
        if (!from.isBefore(to) || Duration.between(from, to).compareTo(MAX_RANGE) > 0) {
            throw new InvalidRequestException(ErrorCode.INVALID_RANGE,
                    "'from' must be before 'to' and at most " + MAX_RANGE.toDays() + " days apart");
        }
    }

    private static void transition(Booking booking, BookingStatus next) {
        try {
            booking.transitionTo(next);
        } catch (IllegalStateException e) {
            throw new ConflictException(ErrorCode.BOOKING_CLOSED, e.getMessage());
        }
    }

}
