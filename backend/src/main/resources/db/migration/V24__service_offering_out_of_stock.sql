-- an employee may mark a treatment out of stock: it stays on price lists but can't be booked
ALTER TABLE service_offering
    ADD COLUMN out_of_stock BOOLEAN NOT NULL DEFAULT FALSE;
