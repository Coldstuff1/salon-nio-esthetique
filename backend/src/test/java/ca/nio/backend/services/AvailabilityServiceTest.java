package ca.nio.backend.services;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import ca.nio.backend.model.Availability;
import ca.nio.backend.model.Booking;
import ca.nio.backend.model.BookingStatus;
import ca.nio.backend.model.TimeOff;
import ca.nio.backend.services.AvailabilityService.Interval;

class AvailabilityServiceTest {

    static final ZoneId ZONE = ZoneId.of("America/Toronto");
    static final LocalDate MONDAY = LocalDate.of(2030, 1, 7);
    static final Instant LONG_AGO = Instant.EPOCH;

    @Test
    void offersSlotsAcrossSplitShiftWhereDurationFits() {
        List<Availability> hours = List.of(
                Availability.of(DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(10, 0)),
                Availability.of(DayOfWeek.MONDAY, LocalTime.of(13, 0), LocalTime.of(13, 45)),
                Availability.of(DayOfWeek.TUESDAY, LocalTime.of(9, 0), LocalTime.of(17, 0)));

        List<Instant> slots = AvailabilityService.computeSlots(MONDAY, ZONE, hours, List.of(), List.of(),
                30, 15, LONG_AGO);

        assertThat(slots).containsExactly(at(9, 0), at(9, 15), at(9, 30), at(13, 0), at(13, 15));
    }

    @Test
    void skipsTimeOffAndExistingBookings() {
        List<Availability> hours = List.of(
                Availability.of(DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(12, 0)));
        List<TimeOff> timeOff = List.of(new TimeOff(UUID.randomUUID(), at(9, 0), at(10, 0), "dentist"));
        List<Interval> busy = List.of(new Interval(at(10, 30), at(11, 30)));

        List<Instant> slots = AvailabilityService.computeSlots(MONDAY, ZONE, hours, timeOff, busy,
                30, 30, LONG_AGO);

        assertThat(slots).containsExactly(at(10, 0), at(11, 30));
    }

    @Test
    void hidesSlotsInThePast() {
        List<Availability> hours = List.of(
                Availability.of(DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(11, 0)));

        List<Instant> slots = AvailabilityService.computeSlots(MONDAY, ZONE, hours, List.of(), List.of(),
                60, 60, at(9, 30));

        assertThat(slots).containsExactly(at(10, 0));
    }

    @Test
    void returnsNothingOnADayOff() {
        List<Availability> hours = List.of(
                Availability.of(DayOfWeek.TUESDAY, LocalTime.of(9, 0), LocalTime.of(17, 0)));

        assertThat(AvailabilityService.computeSlots(MONDAY, ZONE, hours, List.of(), List.of(), 30, 15, LONG_AGO))
                .isEmpty();
    }

    @Test
    void leavesTheCooldownOnBothSidesOfABooking() {
        // 10:15 would end at 10:45, too close to 11:00; the last slot may run into closing time
        assertThat(slotsAround(booking(BookingStatus.RESERVED), 30))
                .containsExactly(at(9, 0), at(9, 15), at(9, 30), at(9, 45), at(10, 0), at(12, 30));
    }

    @Test
    void roundsTheCooldownUpToTheNextSlot() {
        assertThat(slotsAround(booking(BookingStatus.RESERVED), 10)).contains(at(10, 15), at(12, 15))
                .doesNotContain(at(10, 30), at(12, 0));
    }

    @Test
    void booksBackToBackWithoutACooldown() {
        assertThat(slotsAround(booking(BookingStatus.RESERVED), 0)).contains(at(10, 30), at(12, 0))
                .doesNotContain(at(10, 45), at(11, 45));
    }

    @Test
    void aCompletedBookingOnlyKeepsTheCooldownAfterIt() {
        assertThat(slotsAround(booking(BookingStatus.COMPLETED), 30)).contains(at(11, 0), at(11, 30), at(12, 30))
                .doesNotContain(at(11, 45), at(12, 0), at(12, 15));
    }

    /** Half-hour openings from 9:00 to 13:00 around one booking. */
    private static List<Instant> slotsAround(Booking booking, int cooldownMinutes) {
        List<Availability> hours = List.of(
                Availability.of(DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(13, 0)));
        return AvailabilityService.computeSlots(MONDAY, ZONE, hours, List.of(),
                List.of(Interval.blockedBy(booking, Duration.ofMinutes(cooldownMinutes))), 30, 15, LONG_AGO);
    }

    /** From 11:00 to 12:00. */
    private static Booking booking(BookingStatus status) {
        Booking booking = new Booking(UUID.randomUUID(), UUID.randomUUID(), at(11, 0), at(12, 0), List.of(),
                Set.of(), null);
        booking.setStatus(status);
        return booking;
    }

    private static Instant at(int hour, int minute) {
        return ZonedDateTime.of(MONDAY, LocalTime.of(hour, minute), ZONE).toInstant();
    }

}
