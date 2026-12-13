package uk.piggybank.price;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import uk.piggybank.money.Money;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

/**
 * Decides whether a price is a genuine deal, the way a trader judges a move: against recent
 * history, not against the label on the shelf.
 *
 * The rule, with the default settings:
 *   1. "Usual price" is the median of the prices seen for the same product at the same shop in
 *      the 90 days before this one.
 *   2. With fewer than 3 earlier prices there is no "usual" yet: NOT_ENOUGH_HISTORY.
 *   3. At least 10% below usual: GENUINE_DROP. Above usual: PRICE_RISE. Otherwise USUAL_PRICE.
 *   4. Separately, a shop's "was £3" claim is checked. If the "was" price is higher than every
 *      price seen in those 90 days, the advertised saving is inflated, and the verdict says so.
 *
 * This class only does arithmetic on the prices it is given. Fetching the right 90 days of
 * history is PriceService's job, which keeps this part quick and easy to test.
 */
@Component
public class DealDetector {

    private final Duration lookBack;
    private final int minimumHistory;
    private final BigDecimal dropThreshold;

    public DealDetector(@Value("${piggybank.deals.look-back:P90D}") Duration lookBack,
                        @Value("${piggybank.deals.minimum-history:3}") int minimumHistory,
                        @Value("${piggybank.deals.drop-threshold:0.10}") BigDecimal dropThreshold) {
        if (minimumHistory < 1) {
            throw new IllegalArgumentException("minimum-history must be at least 1");
        }
        if (dropThreshold.signum() <= 0 || dropThreshold.compareTo(BigDecimal.ONE) >= 0) {
            throw new IllegalArgumentException("drop-threshold must be between 0 and 1, such as 0.10");
        }
        this.lookBack = lookBack;
        this.minimumHistory = minimumHistory;
        this.dropThreshold = dropThreshold;
    }

    /** How far back the history should go. */
    public Duration lookBack() {
        return lookBack;
    }

    /**
     * @param price         the new price
     * @param wasPrice      the shop's "was" price, or null if it showed none
     * @param earlierPrices prices for the same product and shop within the look-back window,
     *                      not including this one
     */
    public DealVerdict judge(Money price, Money wasPrice, List<Money> earlierPrices) {
        boolean inflated = wasPrice != null
                && !earlierPrices.isEmpty()
                && wasPrice.isGreaterThan(Stats.highest(earlierPrices));

        if (earlierPrices.size() < minimumHistory) {
            return new DealVerdict(DealVerdict.Kind.NOT_ENOUGH_HISTORY, price, null, null, inflated);
        }

        Money usual = Stats.median(earlierPrices);
        if (!usual.isPositive()) {
            // Things given away free have no meaningful "percent below".
            return new DealVerdict(DealVerdict.Kind.NOT_ENOUGH_HISTORY, price, null, null, inflated);
        }
        BigDecimal percentBelow = Stats.percentBelow(usual, price);

        // Compared exactly, with no rounding: price <= usual x (1 - threshold).
        BigDecimal dropLine = BigDecimal.valueOf(usual.pence()).multiply(BigDecimal.ONE.subtract(dropThreshold));
        DealVerdict.Kind kind;
        if (BigDecimal.valueOf(price.pence()).compareTo(dropLine) <= 0) {
            kind = DealVerdict.Kind.GENUINE_DROP;
        } else if (price.isGreaterThan(usual)) {
            kind = DealVerdict.Kind.PRICE_RISE;
        } else {
            kind = DealVerdict.Kind.USUAL_PRICE;
        }
        return new DealVerdict(kind, price, usual, percentBelow, inflated);
    }
}
