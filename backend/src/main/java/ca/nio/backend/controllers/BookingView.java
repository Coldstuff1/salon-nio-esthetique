package ca.nio.backend.controllers;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import ca.nio.backend.model.BilingualText;
import ca.nio.backend.model.Booking;
import ca.nio.backend.model.BookingProductLine;
import ca.nio.backend.model.BookingServiceLine;
import ca.nio.backend.model.BookingStatus;
import ca.nio.backend.model.CancelledBy;
import ca.nio.backend.model.Customer;
import ca.nio.backend.model.Employee;

/**
 * A booking with the names and contact details needed to display it, so clients see who they're booked with
 * and staff see who to expect. Built by {@link BookingViews}.
 *
 * @param employeeLocation where the employee works now, not where they did when it was booked
 * @param employeeLocationDetails the employee's current directions and other information for the appointment
 * @param employeeDisclaimer what the employee currently wants clients to know about booking with them
 * @param cancelledBy whose reason {@code cancellationReason} is; null unless cancelled, and for older cancellations
 */
public record BookingView(UUID id, UUID customerId, String customerName, @Nullable String customerEmail,
                          @Nullable String customerPhone, UUID employeeId, String employeeName,
                          @Nullable String employeeLocation, @Nullable BilingualText employeeLocationDetails,
                          @Nullable BilingualText employeeDisclaimer,
                          Instant startsAt, Instant endsAt,
                          BookingStatus status, int subtotalCents, @Nullable String notes,
                          @Nullable String cancellationReason, @Nullable CancelledBy cancelledBy,
                          List<BookingServiceLine> services, List<BookingProductLine> products) {

    static BookingView of(Booking booking, Customer customer, Employee employee) {
        return new BookingView(booking.getId(), booking.getCustomerId(), customer.getDisplayName(),
                customer.getEmail(), customer.getPhone(), booking.getEmployeeId(), employee.getDisplayName(),
                employee.getLocation(), employee.getLocationDetails(), employee.getDisclaimer(),
                booking.getStartsAt(), booking.getEndsAt(), booking.getStatus(), booking.getSubtotalCents(),
                booking.getNotes(), booking.getCancellationReason(), booking.getCancelledBy(),
                List.copyOf(booking.getServices()),
                booking.getProducts().stream()
                        .sorted(Comparator.comparing((BookingProductLine line) -> line.nameSnapshot().en()))
                        .toList());
    }

}
