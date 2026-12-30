-- where the employee works, in their own words; public, and null when they haven't said
ALTER TABLE employee
    ADD COLUMN location VARCHAR(255);
