package uk.piggybank.price;

import uk.piggybank.money.Money;

import java.math.BigDecimal;

/**
 * What the deal detector concluded about one price.
 *
 * @param kind             the verdict
 * @param price            the price that was judged
 * @param usualPrice       the median of recent prices; null when there was too little history
 * @param percentBelowUsual how far below usual, e.g. 20.0; negative for a rise; null without history
 * @param wasPriceInflated true when the shop's "was" price is higher than any price seen recently,
 *                         so the saving it advertises is bigger than the real one
 */
public record DealVerdict(Kind kind, Money price, Money usualPrice, BigDecimal percentBelowUsual,
                          boolean wasPriceInflated) {

    public enum Kind {
        /** Fewer earlier prices than the detector needs to know what "usual" is. */
        NOT_ENOUGH_HISTORY,
        /** Well below the usual price: worth telling someone about. */
        GENUINE_DROP,
        /** Within the normal range. */
        USUAL_PRICE,
        /** Above the usual price. */
        PRICE_RISE
    }

    public boolean isGenuineDrop() {
        return kind == Kind.GENUINE_DROP;
    }

    /** How much cheaper than usual, or null when there is no usual price to compare with. */
    public Money savingAgainstUsual() {
        return usualPrice == null ? null : usualPrice.minus(price);
    }

    /** One plain sentence, used in alerts, the watchlist and the agent's answers. */
    public String describe() {
        String sentence = switch (kind) {
            case NOT_ENOUGH_HISTORY -> price + ": not enough price history yet to say whether that is good.";
            case GENUINE_DROP -> price + ", " + percentBelowUsual.stripTrailingZeros().toPlainString()
                    + "% below its usual " + usualPrice + ".";
            case USUAL_PRICE -> price + ", about its usual price (" + usualPrice + ").";
            case PRICE_RISE -> price + ", above its usual " + usualPrice + ".";
        };
        return wasPriceInflated
                ? sentence + " The shop's \"was\" price is higher than anything seen recently, so the saving it claims is inflated."
                : sentence;
    }
}
