package uk.piggybank.money;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * Reads amounts that arrive in requests. A bad amount is the caller's mistake, so it becomes a
 * 400 that names the field, rather than a 500 from deep inside the code.
 */
public final class Amounts {

    private Amounts() {
    }

    public static Money required(String field, String text) {
        try {
            return Money.parse(text);
        } catch (IllegalArgumentException bad) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + ": " + bad.getMessage());
        }
    }

    /** The same, but an empty value means "no amount" rather than an error. */
    public static Money optional(String field, String text) {
        return text == null || text.isBlank() ? null : required(field, text);
    }

    /** For prices and budgets, which can be zero but never below it. */
    public static Money notNegative(String field, String text) {
        Money amount = required(field, text);
        if (amount.isNegative()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + ": cannot be negative");
        }
        return amount;
    }

    /** Amount as JSON text, or null when there is no amount. */
    public static String plain(Money amount) {
        return amount == null ? null : amount.toPlainString();
    }
}
