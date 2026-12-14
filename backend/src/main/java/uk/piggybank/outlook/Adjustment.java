package uk.piggybank.outlook;

import uk.piggybank.money.Money;

/**
 * A "what if": spending less on one category from now on, and/or a one-off spend today.
 *
 * @param category   the spending category to cut, as the person labels it ("Eating out"), or null
 * @param cutPercent how much of that category to cut, 0 to 100
 * @param oneOff     a one-off spend today, such as a new coat; zero for none
 */
public record Adjustment(String category, int cutPercent, Money oneOff) {

    public static final Adjustment NONE = new Adjustment(null, 0, Money.ZERO);

    public Adjustment {
        if (cutPercent < 0 || cutPercent > 100) {
            throw new IllegalArgumentException("A cut is between 0% and 100%.");
        }
        if (oneOff.isNegative()) {
            throw new IllegalArgumentException("A one-off spend cannot be negative.");
        }
    }

    public static Adjustment cut(String category, int percent) {
        return new Adjustment(category, percent, Money.ZERO);
    }

    public static Adjustment spend(Money amount) {
        return new Adjustment(null, 0, amount);
    }

    String describe() {
        if (category != null && oneOff.isPositive()) {
            return "spending " + oneOff + " today and cutting " + category + " by " + cutPercent + "%";
        }
        return category != null ? "cutting " + category + " by " + cutPercent + "%" : "spending " + oneOff + " today";
    }
}
