package ca.nio.backend.services;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;
import java.util.UUID;

import org.springframework.stereotype.Service;

import ca.nio.backend.model.Availability;
import ca.nio.backend.model.Booking;
import ca.nio.backend.model.BookingStatus;
import ca.nio.backend.model.Employee;
import ca.nio.backend.model.ServiceOffering;
import ca.nio.backend.model.TimeOff;
import ca.nio.backend.repositories.BookingRepository;

import lombok.RequiredArgsConstructor;

/**
 * Works out when an employee can be booked: weekly hours, minus time off, minus existing reservations, and not
 * on days a chosen treatment has already reached the employee's daily limit. Employees booking their own time can
 * include their days off: time off, and weekdays without hours, see {@link #hoursOn}.
 */
@Service
@RequiredArgsConstructor
public class AvailabilityService {

    private final BookingRepository bookings;
    private final SalonProperties salon;

    /**
     * Start times on {@code date} where {@code durationMinutes} fits entirely within free time, at least
     * {@code cooldown} away from other bookings.
     *
     * @param includeDaysOff whether to offer the employee's days off too
     */
    public List<Instant> freeSlots(Employee employee, LocalDate date, int durationMinutes, Duration cooldown,
                                   boolean includeDaysOff) {
        ZoneId zone = salon.zone();
        Instant dayStart = date.atStartOfDay(zone).toInstant();
        Instant dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant();
        List<Interval> busy = busy(employee, dayStart, dayEnd, cooldown);
        return computeSlots(date, zone, hoursOn(date.getDayOfWeek(), employee.getAvailability(), includeDaysOff),
                includeDaysOff ? List.of() : employee.getTimeOff(), busy,
                durationMinutes, salon.slotStepMinutes(), Instant.now());
    }

    /** Whether other bookings leave {@code [start, end)} free, with {@code cooldown} between them. */
    public boolean isFree(Employee employee, Instant start, Instant end, Duration cooldown) {
        return busy(employee, start, end, cooldown).stream().noneMatch(b -> b.overlaps(start, end));
    }

    /** What existing bookings block around {@code [from, to)}. */
    private List<Interval> busy(Employee employee, Instant from, Instant to, Duration cooldown) {
        // a completed booking no longer holds its time, but the employee still gets the cooldown after it
        List<BookingStatus> statuses = cooldown.isZero() ? List.of(BookingStatus.RESERVED)
                : List.of(BookingStatus.RESERVED, BookingStatus.COMPLETED);
        return bookings.findByEmployeeIdAndStatusInAndStartsAtBeforeAndEndsAtAfter(
                        employee.getId(), statuses, to.plus(cooldown), from.minus(cooldown)).stream()
                .map(b -> Interval.blockedBy(b, cooldown))
                .toList();
    }

    /**
     * The first of {@code serviceTypeIds} that the employee caps per day and that already has that many
     * uncancelled bookings starting on {@code date}; empty if all of them can still be booked that day.
     */
    public Optional<ServiceOffering> fullOn(Employee employee, LocalDate date, Collection<UUID> serviceTypeIds) {
        ZoneId zone = salon.zone();
        Instant dayStart = date.atStartOfDay(zone).toInstant();
        Instant dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant();
        return serviceTypeIds.stream()
                .flatMap(id -> employee.serviceOffering(id).stream())
                .filter(o -> o.dailyLimit() != null)
                .filter(o -> bookings.countUncancelledWithServiceStartingBetween(employee.getId(),
                        o.serviceTypeId(), dayStart, dayEnd) >= o.dailyLimit())
                .findFirst();
    }

    /**
     * Whether {@code [start, end)} lies inside one weekly window and doesn't touch any time off.
     *
     * @param includeDaysOff whether the employee's days off count as working hours
     */
    public boolean isWithinWorkingHours(Employee employee, Instant start, Instant end, boolean includeDaysOff) {
        ZoneId zone = salon.zone();
        ZonedDateTime localStart = start.atZone(zone);
        ZonedDateTime localEnd = end.atZone(zone);
        if (!localStart.toLocalDate().equals(localEnd.toLocalDate())) {
            return false;
        }
        LocalTime from = localStart.toLocalTime();
        LocalTime to = localEnd.toLocalTime();
        boolean inWindow = hoursOn(localStart.getDayOfWeek(), employee.getAvailability(), includeDaysOff).stream()
                .anyMatch(a -> !from.isBefore(a.startTime()) && !to.isAfter(a.endTime()));
        return inWindow
                && (includeDaysOff || employee.getTimeOff().stream().noneMatch(t -> t.overlaps(start, end)));
    }

    /**
     * The weekly windows on {@code day}. With {@code includeDaysOff}, a day without any gets one from the earliest
     * start to the latest end of the whole week; there is still none if the week is empty.
     */
    static List<Availability> hoursOn(DayOfWeek day, Collection<Availability> week, boolean includeDaysOff) {
        List<Availability> hours = week.stream().filter(a -> a.day() == day).toList();
        if (!hours.isEmpty() || !includeDaysOff || week.isEmpty()) {
            return hours;
        }
        LocalTime earliest = week.stream().map(Availability::startTime).min(Comparator.naturalOrder()).orElseThrow();
        LocalTime latest = week.stream().map(Availability::endTime).max(Comparator.naturalOrder()).orElseThrow();
        return List.of(Availability.of(day, earliest, latest));
    }

    static List<Instant> computeSlots(LocalDate date, ZoneId zone, Collection<Availability> availability,
                                      Collection<TimeOff> timeOff, Collection<Interval> busy,
                                      int durationMinutes, int stepMinutes, Instant notBefore) {
        Duration duration = Duration.ofMinutes(durationMinutes);
        TreeSet<Instant> slots = new TreeSet<>();
        availability.stream()
                .filter(a -> a.day() == date.getDayOfWeek())
                .sorted(Comparator.comparing(Availability::startTime))
                .forEach(window -> {
                    int windowEnd = window.endTime().toSecondOfDay() / 60;
                    for (int minute = window.startTime().toSecondOfDay() / 60;
                         minute + durationMinutes <= windowEnd;
                         minute += stepMinutes) {
                        Instant start = ZonedDateTime.of(date, LocalTime.ofSecondOfDay(minute * 60L), zone)
                                .toInstant();
                        Instant end = start.plus(duration);
                        if (start.isBefore(notBefore)
                                || timeOff.stream().anyMatch(t -> t.overlaps(start, end))
                                || busy.stream().anyMatch(b -> b.overlaps(start, end))) {
                            continue;
                        }
                        slots.add(start);
                    }
                });
        return List.copyOf(slots);
    }

    record Interval(Instant start, Instant end) {

        /**
         * The time another service can't touch: the booking and the cooldown after it, plus as much before it for
         * the other service's own cooldown. Once completed, only the cooldown after it is left.
         */
        static Interval blockedBy(Booking booking, Duration cooldown) {
            Instant start = booking.getStatus() == BookingStatus.COMPLETED ? booking.getEndsAt()
                    : booking.getStartsAt().minus(cooldown);
            return new Interval(start, booking.getEndsAt().plus(cooldown));
        }

        boolean overlaps(Instant otherStart, Instant otherEnd) {
            return start.isBefore(otherEnd) && otherStart.isBefore(end);
        }

    }

}
