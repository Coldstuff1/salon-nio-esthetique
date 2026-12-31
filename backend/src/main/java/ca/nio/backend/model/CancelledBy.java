package ca.nio.backend.model;

/** Which side cancelled a booking: its customer, or the salon (the employee or an admin). */
public enum CancelledBy {
    CUSTOMER,
    SALON
}
