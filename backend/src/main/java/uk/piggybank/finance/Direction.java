package uk.piggybank.finance;

import java.util.Locale;

/** Whether a regular payment brings money in (pay, a loan) or takes it out (rent, a subscription). */
public enum Direction {
    IN,
    OUT;

    /** "In", "income", "pay" mean money in. Anything else means money out, the safer guess. */
    public static Direction parse(String text) {
        String words = text == null ? "" : text.strip().toLowerCase(Locale.ROOT);
        return words.equals("in") || words.startsWith("income") || words.equals("pay") || words.equals("money in")
                ? IN
                : OUT;
    }
}
