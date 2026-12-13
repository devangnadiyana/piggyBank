package uk.piggybank.price;

import uk.piggybank.money.Money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * The small bits of statistics the deal detector uses, kept apart so each can be tested alone.
 */
public final class Stats {

    private Stats() {
    }

    /**
     * The middle price once the prices are sorted. With an even number of prices, the average of
     * the two middle ones, rounded to the penny (an exact half penny to the even penny).
     *
     * Why the median and not the average: one strange price, such as a misread receipt or a
     * one-day clearance, pulls an average a long way and a median hardly at all.
     */
    public static Money median(List<Money> prices) {
        if (prices.isEmpty()) {
            throw new IllegalArgumentException("The median of no prices is undefined");
        }
        List<Long> sorted = prices.stream().map(Money::pence).sorted().toList();
        int middle = sorted.size() / 2;
        if (sorted.size() % 2 == 1) {
            return Money.ofPence(sorted.get(middle));
        }
        BigDecimal twoMiddles = BigDecimal.valueOf(sorted.get(middle - 1)).add(BigDecimal.valueOf(sorted.get(middle)));
        return Money.ofPence(twoMiddles.divide(BigDecimal.TWO, 0, RoundingMode.HALF_EVEN).longValueExact());
    }

    public static Money highest(List<Money> prices) {
        return prices.stream().max(Money::compareTo)
                .orElseThrow(() -> new IllegalArgumentException("The highest of no prices is undefined"));
    }

    public static Money lowest(List<Money> prices) {
        return prices.stream().min(Money::compareTo)
                .orElseThrow(() -> new IllegalArgumentException("The lowest of no prices is undefined"));
    }

    /**
     * How far below the reference a price is, in percent, to one decimal place: (1.40, 1.12) gives
     * 20.0. Negative when the price is above the reference.
     */
    public static BigDecimal percentBelow(Money reference, Money price) {
        if (!reference.isPositive()) {
            throw new IllegalArgumentException("Cannot compare against a reference of " + reference);
        }
        return BigDecimal.valueOf(reference.pence() - price.pence())
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(reference.pence()), 1, RoundingMode.HALF_EVEN);
    }
}
