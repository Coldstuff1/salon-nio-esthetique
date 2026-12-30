package ca.nio.backend.repositories;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.query.Param;

import ca.nio.backend.model.Customer;

public interface CustomerRepository extends ListCrudRepository<Customer, UUID> {

    /**
     * @param text   part of a name or email, lowercase and without accents
     * @param digits part of a phone number, digits only; empty to leave phones out
     */
    @Query("""
            SELECT * FROM customer
            WHERE strpos(translate(lower(display_name), 'àâäçéèêëîïôöùûüÿ', 'aaaceeeeiioouuuy'), :text) > 0
               OR strpos(lower(email), :text) > 0
               OR (:digits <> '' AND strpos(regexp_replace(phone, '[^0-9]', '', 'g'), :digits) > 0)
            ORDER BY display_name, id
            LIMIT :max
            """)
    List<Customer> search(@Param("text") String text, @Param("digits") String digits, @Param("max") int max);

    @Query("SELECT COUNT(*) FROM customer WHERE lower(email) = lower(:email)")
    long countByEmail(@Param("email") String email);

    /** The customer an employee entered under this email, if they haven't signed up since. */
    @Query("SELECT * FROM customer WHERE created_by IS NOT NULL AND lower(email) = lower(:email)")
    Optional<Customer> findEnteredByEmail(@Param("email") String email);

    @Modifying
    @Query("UPDATE booking SET customer_id = :to, version = version + 1 WHERE customer_id = :from")
    void moveBookings(@Param("from") UUID from, @Param("to") UUID to);

    @Modifying
    @Query("UPDATE notification SET recipient_id = :to WHERE recipient_id = :from")
    void moveNotifications(@Param("from") UUID from, @Param("to") UUID to);

    /** Keeps emails they unsubscribed from turned off. */
    @Modifying
    @Query("""
            INSERT INTO notification_preference (recipient_id, type, channel, enabled, updated_at)
            SELECT :to, type, channel, enabled, updated_at FROM notification_preference WHERE recipient_id = :from
            ON CONFLICT DO NOTHING
            """)
    void copyNotificationPreferences(@Param("from") UUID from, @Param("to") UUID to);

    @Modifying
    @Query("DELETE FROM notification_preference WHERE recipient_id = :id")
    void deleteNotificationPreferences(@Param("id") UUID id);

}
