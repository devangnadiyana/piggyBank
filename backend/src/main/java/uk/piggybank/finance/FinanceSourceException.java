package uk.piggybank.finance;

/** A money source could not be read. The message says why in plain English, for the person to act on. */
public class FinanceSourceException extends RuntimeException {

    public FinanceSourceException(String message) {
        super(message);
    }

    public FinanceSourceException(String message, Throwable cause) {
        super(message, cause);
    }
}
