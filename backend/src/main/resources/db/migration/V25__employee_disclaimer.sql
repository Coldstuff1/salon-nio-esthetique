-- anything the employee wants clients to know before they book, in English, French or both; public
ALTER TABLE employee
    ADD COLUMN disclaimer_en VARCHAR(2000),
    ADD COLUMN disclaimer_fr VARCHAR(2000);
