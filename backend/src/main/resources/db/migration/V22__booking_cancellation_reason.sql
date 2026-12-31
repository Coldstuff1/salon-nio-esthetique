-- why a booking was cancelled, in the words of whoever cancelled it, and which side that was; both null for
-- bookings cancelled before this was recorded, and the reason also when none was given
ALTER TABLE booking
    ADD COLUMN cancellation_reason VARCHAR(500),
    ADD COLUMN cancelled_by        VARCHAR(20) CHECK (cancelled_by IN ('CUSTOMER', 'SALON'));
