-- how many days ahead clients can book an employee; null means the salon's default
ALTER TABLE employee
    ADD COLUMN booking_horizon_days INTEGER CHECK (booking_horizon_days BETWEEN 1 AND 365);
