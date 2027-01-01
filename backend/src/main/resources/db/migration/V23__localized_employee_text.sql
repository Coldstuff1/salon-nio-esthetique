-- employees write these in English, French or both; what's there today becomes the English, like the catalog in V5
ALTER TABLE employee RENAME COLUMN bio TO bio_en;
ALTER TABLE employee RENAME COLUMN location_details TO location_details_en;
ALTER TABLE employee
    ADD COLUMN bio_fr              TEXT,
    ADD COLUMN location_details_fr VARCHAR(1000);
