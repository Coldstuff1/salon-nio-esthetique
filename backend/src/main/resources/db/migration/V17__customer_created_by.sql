-- the employee who entered the customer, e.g. for a booking made over the phone; null when the customer signed
-- up. These customers' ids are random rather than Keycloak subjects, until they sign up with the same email.
ALTER TABLE customer
    ADD COLUMN created_by UUID REFERENCES employee (id);

CREATE UNIQUE INDEX customer_entered_email_idx ON customer (lower(email)) WHERE created_by IS NOT NULL;
