package ca.nio.backend.services;

import org.jspecify.annotations.Nullable;

/** Someone without an account yet, as an employee enters them while booking on their behalf. */
public record NewCustomer(String displayName, String phone, @Nullable String email) {
}
