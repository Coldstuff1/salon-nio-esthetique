package ca.nio.backend.model;

import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** @param bookedBy the client, or the employee who booked on their behalf; null in events from before it was kept */
public record BookingReserved(UUID bookingId, UUID customerId, UUID employeeId, Instant startsAt,
                              @Nullable UUID bookedBy) {
}
