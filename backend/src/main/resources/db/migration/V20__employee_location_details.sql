-- directions and other information for clients who have booked; not public, and null when there's none
ALTER TABLE employee
    ADD COLUMN location_details VARCHAR(1000);
