package ca.nio.backend.model;

import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * A one-off block where clients can't book the employee (vacation, sick day...); the employee still can.
 */
public record TimeOff(UUID id, Instant startsAt, Instant endsAt, @Nullable String reason) {

    public TimeOff {
        if (!startsAt.isBefore(endsAt)) {
            throw new IllegalArgumentException("startsAt must be before endsAt");
        }
    }

    public boolean overlaps(Instant start, Instant end) {
        return startsAt.isBefore(end) && start.isBefore(endsAt);
    }

}
