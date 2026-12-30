-- how many hours before the start clients must book an employee; 0 means no minimum
ALTER TABLE employee
    ADD COLUMN booking_notice_hours INTEGER NOT NULL DEFAULT 0 CHECK (booking_notice_hours BETWEEN 0 AND 72);
