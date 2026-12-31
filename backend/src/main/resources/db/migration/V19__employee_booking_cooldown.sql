-- how many minutes clients must leave free after each of an employee's bookings; 0 means none
ALTER TABLE employee
    ADD COLUMN booking_cooldown_minutes INTEGER NOT NULL DEFAULT 0
        CHECK (booking_cooldown_minutes BETWEEN 0 AND 240);
