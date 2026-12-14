package uk.piggybank.spending;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * The broad kind of a spend, read from whatever category the person typed ("Groceries",
 * "Eating out", "Bus", "Netflix subscription"...).
 *
 * FOOD counts against the weekly food budget. BILLS are regular payments: they are planned from the
 * Pay and bills table, so a bill that is also logged as a spend is not counted again as everyday
 * spending.
 */
public enum SpendKind {
    FOOD,
    TRANSPORT,
    BILLS,
    OTHER;

    private static final Pattern BILLS_WORDS = Pattern.compile(
            "\\b(bills?|rent|utilit(y|ies)|council tax|phone|mobile|internet|broadband|subscriptions?|insurance|loans?|energy|gas|electric(ity)?|water)\\b");
    private static final Pattern FOOD_WORDS = Pattern.compile(
            "\\b(grocer(y|ies)|food|supermarkets?|eating out|restaurants?|take-?aways?|take away|caf[eé]s?|coffee|lunch|dinner|breakfast|snacks?|meals?)\\b");
    private static final Pattern TRANSPORT_WORDS = Pattern.compile(
            "\\b(transport|travel|bus(es)?|trains?|rail|taxis?|uber|fuel|petrol|parking|tube)\\b");

    public static SpendKind of(String category) {
        String words = category == null ? "" : category.toLowerCase(Locale.ROOT);
        if (BILLS_WORDS.matcher(words).find()) {
            return BILLS;
        }
        if (FOOD_WORDS.matcher(words).find()) {
            return FOOD;
        }
        if (TRANSPORT_WORDS.matcher(words).find()) {
            return TRANSPORT;
        }
        return OTHER;
    }
}
