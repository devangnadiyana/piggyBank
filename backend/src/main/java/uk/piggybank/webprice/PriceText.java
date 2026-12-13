package uk.piggybank.webprice;

import uk.piggybank.money.Money;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds a price in text taken from a web page: "£1.25", "Clubcard Price £1.10", "£2", "85p".
 */
public final class PriceText {

    // £, optional spaces, digits with optional thousands commas, optional pence: £1,234.50
    private static final Pattern POUNDS = Pattern.compile("£\\s*(\\d+(?:,\\d{3})*(?:\\.\\d{1,2})?)");
    // A whole number of pence followed by "p" as a word on its own: 85p
    private static final Pattern PENCE = Pattern.compile("\\b(\\d{1,4})\\s?p\\b");

    private PriceText() {
    }

    /** The first price in the text, or empty if there is none. */
    public static Optional<Money> parse(String text) {
        if (text == null) {
            return Optional.empty();
        }
        Matcher pounds = POUNDS.matcher(text);
        if (pounds.find()) {
            return Optional.of(Money.parse(pounds.group(1)));
        }
        Matcher pence = PENCE.matcher(text);
        if (pence.find()) {
            return Optional.of(Money.ofPence(Long.parseLong(pence.group(1))));
        }
        return Optional.empty();
    }
}
