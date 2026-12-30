package ca.nio.backend.model;

import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * App-side profile of a client. The id is the Keycloak subject; credentials live in Keycloak only. A customer an
 * employee entered has a random id and no account, until they sign up with the same email.
 */
@Getter
@Setter
@NoArgsConstructor
public class Customer {

    @Id
    private UUID id;
    private String displayName;
    private String email;
    private String phone;
    private Instant createdAt;
    /** The employee who entered them; null when they signed up themselves. */
    private @Nullable UUID createdBy;
    @Version
    private Integer version;

    public Customer(UUID id, String displayName, String email) {
        this.id = id;
        this.displayName = displayName;
        this.email = email;
        this.createdAt = Instant.now();
    }

    public static Customer enteredBy(UUID employeeId, String displayName, @Nullable String email, String phone) {
        Customer customer = new Customer(UUID.randomUUID(), displayName, email);
        customer.phone = phone;
        customer.createdBy = employeeId;
        return customer;
    }

}
