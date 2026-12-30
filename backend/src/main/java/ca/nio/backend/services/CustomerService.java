package ca.nio.backend.services;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ca.nio.backend.model.Customer;
import ca.nio.backend.repositories.CustomerRepository;
import lombok.RequiredArgsConstructor;

/**
 * Customers as employees handle them: finding someone on file, or entering someone who has no account.
 */
@Service
@RequiredArgsConstructor
public class CustomerService {

    static final int MAX_MATCHES = 10;
    /** Fewer digits than this say too little to match phone numbers on. */
    static final int MIN_PHONE_DIGITS = 3;

    private final CustomerRepository customers;

    /** Customers whose name, email or phone contains the text, ignoring case, accents and phone punctuation. */
    @Transactional(readOnly = true)
    public List<Customer> search(String text) {
        String plain = Normalizer.normalize(text.strip(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
        return customers.search(plain, phoneDigits(plain), MAX_MATCHES);
    }

    /** Files a new customer; an email already on file means they're there already. */
    @Transactional
    public Customer enter(UUID employeeId, NewCustomer details) {
        String email = details.email() == null || details.email().isBlank() ? null : details.email().strip();
        if (email != null && customers.countByEmail(email) > 0) {
            throw new ConflictException(ErrorCode.CUSTOMER_EXISTS, "A customer with that email is already on file");
        }
        return customers.save(Customer.enteredBy(employeeId, details.displayName().strip(), email,
                details.phone().strip()));
    }

    /** The digits to look for in phone numbers, without the +1 most are saved without; empty for other text. */
    private static String phoneDigits(String text) {
        if (!text.matches("[0-9+()\\-. ]+")) {
            return "";
        }
        String digits = text.replaceAll("[^0-9]", "");
        if (digits.length() == 11 && digits.startsWith("1")) {
            digits = digits.substring(1);
        }
        return digits.length() < MIN_PHONE_DIGITS ? "" : digits;
    }

}
