package ca.nio.backend.controllers;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import ca.nio.backend.controllers.CatalogAdminController.BilingualRequest;
import ca.nio.backend.controllers.CatalogAdminController.BioRequest;
import ca.nio.backend.model.Availability;
import ca.nio.backend.model.BilingualText;
import ca.nio.backend.model.Customer;
import ca.nio.backend.model.Employee;
import ca.nio.backend.model.ProductOffering;
import ca.nio.backend.model.ServiceOffering;
import ca.nio.backend.model.TimeOff;
import ca.nio.backend.repositories.EmployeeRepository;
import ca.nio.backend.services.BookingService;
import ca.nio.backend.services.CurrentUserService;
import ca.nio.backend.services.CustomerService;
import ca.nio.backend.services.MediaService;
import ca.nio.backend.services.NewCustomer;
import ca.nio.backend.services.ProductSelection;
import ca.nio.backend.services.ReserveCommand;
import ca.nio.backend.services.StaffService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

/**
 * An employee managing their own hours, prices, stock, and schedule.
 */
@RestController
@RequestMapping("/api/staff/me")
@PreAuthorize("hasRole('EMPLOYEE')")
@RequiredArgsConstructor
public class StaffController {

    private final CurrentUserService currentUser;
    private final StaffService staffService;
    private final BookingService bookingService;
    private final CustomerService customerService;
    private final EmployeeRepository employees;
    private final MediaService mediaService;
    private final BookingViews views;

    @GetMapping
    public StaffProfile profile(@AuthenticationPrincipal Jwt jwt) {
        return profile(currentUser.employee(jwt));
    }

    @PutMapping
    public StaffProfile updateProfile(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ProfileRequest request) {
        Employee employee = currentUser.employee(jwt);
        employee.setDisplayName(request.displayName());
        employee.setBio(CatalogAdminController.text(request.bio()));
        employee.setLocation(StringUtils.hasText(request.location()) ? request.location().strip() : null);
        employee.setLocationDetails(CatalogAdminController.text(request.locationDetails()));
        employee.setDisclaimer(CatalogAdminController.text(request.disclaimer()));
        return profile(employees.save(employee));
    }

    /** Attaches a photo uploaded through {@code POST /api/media/uploads}. */
    @PutMapping("/photo")
    public StaffProfile setPhoto(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PhotoRequest request) {
        UUID id = currentUser.employee(jwt).getId();
        return profile(staffService.setPhoto(id, id, request.mediaId()));
    }

    @DeleteMapping("/photo")
    public StaffProfile removePhoto(@AuthenticationPrincipal Jwt jwt) {
        UUID id = currentUser.employee(jwt).getId();
        return profile(staffService.setPhoto(id, id, null));
    }

    @PutMapping("/availability")
    public StaffProfile replaceAvailability(@AuthenticationPrincipal Jwt jwt,
                                            @RequestBody @Size(max = 50) List<@Valid AvailabilityRequest> windows) {
        UUID id = currentUser.employee(jwt).getId();
        return profile(staffService.replaceAvailability(id, windows.stream()
                .map(w -> new Availability(w.dayOfWeek(), w.startTime(), w.endTime()))
                .toList()));
    }

    /** Sets how far ahead clients can book this employee. */
    @PutMapping("/booking-horizon")
    public StaffProfile setBookingHorizon(@AuthenticationPrincipal Jwt jwt,
                                          @Valid @RequestBody BookingHorizonRequest request) {
        return profile(staffService.setBookingHorizon(currentUser.employee(jwt).getId(), request.days()));
    }

    /** Sets how many hours before the start clients must book this employee. */
    @PutMapping("/booking-notice")
    public StaffProfile setBookingNotice(@AuthenticationPrincipal Jwt jwt,
                                         @Valid @RequestBody BookingNoticeRequest request) {
        return profile(staffService.setBookingNotice(currentUser.employee(jwt).getId(), request.hours()));
    }

    /** Sets how many minutes clients must leave free after each of this employee's bookings. */
    @PutMapping("/booking-cooldown")
    public StaffProfile setBookingCooldown(@AuthenticationPrincipal Jwt jwt,
                                           @Valid @RequestBody BookingCooldownRequest request) {
        return profile(staffService.setBookingCooldown(currentUser.employee(jwt).getId(), request.minutes()));
    }

    @PostMapping("/time-off")
    @ResponseStatus(HttpStatus.CREATED)
    public TimeOff addTimeOff(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody TimeOffRequest request) {
        UUID id = currentUser.employee(jwt).getId();
        return staffService.addTimeOff(id, request.startsAt(), request.endsAt(), request.reason());
    }

    @DeleteMapping("/time-off/{timeOffId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeTimeOff(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID timeOffId) {
        staffService.removeTimeOff(currentUser.employee(jwt).getId(), timeOffId);
    }

    @PutMapping("/service-offerings/{serviceTypeId}")
    public StaffProfile putServiceOffering(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID serviceTypeId,
                                           @Valid @RequestBody ServiceOfferingRequest request) {
        UUID id = currentUser.employee(jwt).getId();
        return profile(staffService.putServiceOffering(id, new ServiceOffering(serviceTypeId,
                request.priceCents(), request.durationMinutes(), request.active() == null || request.active(),
                request.displayOrder(), request.dailyLimit(), Boolean.TRUE.equals(request.outOfStock()))));
    }

    @PutMapping("/product-offerings/{productId}")
    public StaffProfile putProductOffering(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID productId,
                                           @Valid @RequestBody ProductOfferingRequest request) {
        UUID id = currentUser.employee(jwt).getId();
        return profile(staffService.putProductOffering(id, new ProductOffering(productId, request.priceCents(),
                request.costCents(), request.quantityOnHand(), request.active() == null || request.active())));
    }

    @GetMapping("/schedule")
    public List<BookingView> schedule(@AuthenticationPrincipal Jwt jwt, @RequestParam Instant from,
                                      @RequestParam Instant to) {
        return views.of(bookingService.schedule(currentUser.employee(jwt).getId(), from, to));
    }

    /**
     * Start times the employee can book for a customer, past their notice, horizon and cooldown for clients, and on
     * their days off.
     */
    @GetMapping("/slots")
    public List<Instant> slots(@AuthenticationPrincipal Jwt jwt, @RequestParam LocalDate date,
                               @RequestParam @Size(max = 10) List<UUID> serviceIds) {
        return bookingService.staffSlots(currentUser.employee(jwt).getId(), date, serviceIds);
    }

    /** Books the employee's own time for a customer, on file or new. */
    @PostMapping("/bookings")
    @ResponseStatus(HttpStatus.CREATED)
    public BookingView book(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody StaffBookingRequest request) {
        NewCustomerRequest entered = request.newCustomer();
        return views.of(bookingService.reserveForCustomer(request.customerId(),
                entered == null ? null : new NewCustomer(entered.displayName(), entered.phone(), entered.email()),
                new ReserveCommand(currentUser.employee(jwt).getId(), request.startsAt(), request.serviceIds(),
                        request.products(), request.notes())));
    }

    /** Finds customers of the whole salon. A POST, so names and phone numbers stay out of URLs and logs. */
    @PostMapping("/customers/search")
    public List<CustomerMatch> searchCustomers(@AuthenticationPrincipal Jwt jwt,
                                               @Valid @RequestBody CustomerSearchRequest request) {
        currentUser.employee(jwt); // refuses deactivated employees
        return customerService.search(request.text()).stream().map(CustomerMatch::of).toList();
    }

    private StaffProfile profile(Employee employee) {
        return StaffProfile.of(employee, mediaService.url(employee.getPhotoId()),
                bookingService.defaultBookingHorizonDays());
    }

    /** Exactly one of {@code customerId} and {@code newCustomer} is given. */
    public record StaffBookingRequest(@Nullable UUID customerId, @Valid @Nullable NewCustomerRequest newCustomer,
                                      @NotNull Instant startsAt,
                                      @NotEmpty @Size(max = 10) List<UUID> serviceIds,
                                      @Size(max = 10) @Nullable List<@Valid ProductSelection> products,
                                      @Size(max = 1000) @Nullable String notes) {
    }

    public record NewCustomerRequest(@NotBlank @Size(max = 120) String displayName,
                                     @NotBlank @Size(max = 30)
                                     @Pattern(regexp = "[+(\\-. ]*[0-9][0-9+()\\-. ]*") String phone,
                                     @Email @Size(max = 255) @Nullable String email) {
    }

    /** @param text part of a name, email or phone number */
    public record CustomerSearchRequest(@NotBlank @Size(min = 3, max = 120) String text) {
    }

    public record CustomerMatch(UUID id, String displayName, @Nullable String email, @Nullable String phone) {

        static CustomerMatch of(Customer customer) {
            return new CustomerMatch(customer.getId(), customer.getDisplayName(), customer.getEmail(),
                    customer.getPhone());
        }

    }

    public record PhotoRequest(@NotNull UUID mediaId) {
    }

    public record LocationDetailsRequest(@Size(max = 1000) @Nullable String en, @Size(max = 1000) @Nullable String fr)
            implements BilingualRequest {
    }

    public record DisclaimerRequest(@Size(max = 2000) @Nullable String en, @Size(max = 2000) @Nullable String fr)
            implements BilingualRequest {
    }

    /**
     * @param location        where clients go for their appointment, shown publicly; null or blank for none
     * @param locationDetails directions and other information, shown only to clients who booked; null or blank for none
     * @param disclaimer      what clients should know before they book, shown publicly; null or blank for none
     */
    public record ProfileRequest(@NotBlank @Size(max = 120) String displayName,
                                 @Nullable @Valid BioRequest bio,
                                 @Size(max = 255) @Nullable String location,
                                 @Nullable @Valid LocationDetailsRequest locationDetails,
                                 @Nullable @Valid DisclaimerRequest disclaimer) {
    }

    public record AvailabilityRequest(@Min(1) @Max(7) int dayOfWeek, @NotNull LocalTime startTime,
                                      @NotNull LocalTime endTime) {
    }

    /** @param days how many days ahead clients can book; null for the salon's default */
    public record BookingHorizonRequest(@Min(1) @Max(365) @Nullable Integer days) {
    }

    /** @param hours how many hours before the start clients must book; 0 for no minimum */
    public record BookingNoticeRequest(@NotNull @Min(0) @Max(72) Integer hours) {
    }

    /** @param minutes how many minutes clients must leave free after each booking; 0 for none */
    public record BookingCooldownRequest(@NotNull @Min(0) @Max(240) Integer minutes) {
    }

    public record TimeOffRequest(@NotNull Instant startsAt, @NotNull Instant endsAt,
                                 @Size(max = 255) @Nullable String reason) {
    }

    /**
     * @param displayOrder where the treatment sits in the employee's list, 1 first; null lists it alphabetically
     * @param dailyLimit   the most bookings of the treatment the employee takes per day; null for no limit
     * @param outOfStock   whether to keep the treatment listed but refuse new bookings of it; null for false
     */
    public record ServiceOfferingRequest(@Min(0) @Max(1_000_000) int priceCents,
                                         @Min(5) @Max(600) int durationMinutes,
                                         @Nullable Boolean active,
                                         @Min(1) @Max(999) @Nullable Integer displayOrder,
                                         @Min(1) @Max(99) @Nullable Integer dailyLimit,
                                         @Nullable Boolean outOfStock) {
    }

    public record ProductOfferingRequest(@Min(0) @Max(1_000_000) int priceCents,
                                         @Min(0) @Max(1_000_000) int costCents,
                                         @Min(0) @Max(100_000) int quantityOnHand,
                                         @Nullable Boolean active) {
    }

    /**
     * @param bookingHorizonDays        the employee's own limit on how far ahead clients book; null for the default
     * @param defaultBookingHorizonDays the salon's limit, for employees without their own
     * @param bookingNoticeHours        how many hours before the start clients must book; 0 for no minimum
     * @param bookingCooldownMinutes    how many minutes clients must leave free after each booking; 0 for none
     */
    public record StaffProfile(UUID id, String displayName, @Nullable BilingualText bio, @Nullable String location,
                               @Nullable BilingualText locationDetails, @Nullable BilingualText disclaimer,
                               @Nullable URI photoUrl,
                               boolean active,
                               @Nullable Integer bookingHorizonDays, long defaultBookingHorizonDays,
                               int bookingNoticeHours, int bookingCooldownMinutes,
                               List<Availability> availability, List<TimeOff> timeOff,
                               Set<ServiceOffering> serviceOfferings, Set<ProductOffering> productOfferings) {

        static StaffProfile of(Employee employee, @Nullable URI photoUrl, long defaultBookingHorizonDays) {
            return new StaffProfile(employee.getId(), employee.getDisplayName(), employee.getBio(),
                    employee.getLocation(), employee.getLocationDetails(), employee.getDisclaimer(), photoUrl,
                    employee.isActive(), employee.getBookingHorizonDays(), defaultBookingHorizonDays,
                    employee.getBookingNoticeHours(), employee.getBookingCooldownMinutes(),
                    employee.getAvailability().stream()
                            .sorted(Comparator.comparingInt(Availability::dayOfWeek)
                                    .thenComparing(Availability::startTime))
                            .toList(),
                    employee.getTimeOff().stream().sorted(Comparator.comparing(TimeOff::startsAt)).toList(),
                    employee.getServiceOfferings(), employee.getProductOfferings());
        }

    }

}
