package uk.piggybank.money;

import com.fasterxml.jackson.annotation.JsonValue;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;

/**
 * An amount of pounds sterling, held as a whole number of pence.
 *
 * Money is never a double here. In floating point 0.10 + 0.20 is 0.30000000000000004, and a money
 * app that drifts by a penny is one nobody trusts. A long holds whole pence exactly, so every sum
 * in piggyBank is exact.
 *
 * Amounts can be negative: a receipt line for a discount is -£0.50, and a price change can go
 * either way. Where a negative amount makes no sense (a shelf price), the code that creates it
 * checks.
 */
public record Money(long pence) implements Comparable<Money> {

    public static final Money ZERO = new Money(0);

    public static Money ofPence(long pence) {
        return new Money(pence);
    }

    /**
     * Reads "1.25", "£1.25", "-0.50", "1,234.50" or "3".
     *
     * Rejects fractions of a penny such as "1.234": quietly rounding someone's money is a bug.
     */
    public static Money parse(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("No amount given");
        }
        String cleaned = text.strip().replace("£", "").replace(",", "");
        BigDecimal pounds;
        try {
            pounds = new BigDecimal(cleaned);
        } catch (NumberFormatException notANumber) {
            throw new IllegalArgumentException("Not an amount of money: " + text);
        }
        try {
            // movePointRight(2) turns pounds into pence: 1.25 -> 125. UNNECESSARY means "fail
            // rather than round", which catches 1.234.
            return new Money(pounds.movePointRight(2).setScale(0, RoundingMode.UNNECESSARY).longValueExact());
        } catch (ArithmeticException fractionOfAPenny) {
            throw new IllegalArgumentException("Money has at most two decimal places: " + text);
        }
    }

    /**
     * Pounds from a source that can hold fractions of a penny, such as a number column in Notion.
     * Rounds to the nearest penny (exact halves to the even penny), because there is no fraction
     * of a penny to keep.
     */
    public static Money ofPounds(BigDecimal pounds) {
        return new Money(pounds.movePointRight(2).setScale(0, RoundingMode.HALF_EVEN).longValueExact());
    }

    /** Adds up any number of amounts. Math.addExact fails loudly instead of overflowing silently. */
    public static Money sum(Collection<Money> amounts) {
        long total = 0;
        for (Money amount : amounts) {
            total = Math.addExact(total, amount.pence);
        }
        return new Money(total);
    }

    public static Money min(Money a, Money b) {
        return a.pence <= b.pence ? a : b;
    }

    public static Money max(Money a, Money b) {
        return a.pence >= b.pence ? a : b;
    }

    public Money plus(Money other) {
        return new Money(Math.addExact(pence, other.pence));
    }

    public Money minus(Money other) {
        return new Money(Math.subtractExact(pence, other.pence));
    }

    public Money times(long count) {
        return new Money(Math.multiplyExact(pence, count));
    }

    /**
     * Multiplies by a factor such as 0.9 and rounds to the nearest penny. An exact half penny goes
     * to the even penny (12.5p becomes 12p, 17.5p becomes 18p), so rounding does not drift upwards
     * over many sums. Banks call this "banker's rounding".
     */
    public Money times(BigDecimal factor) {
        BigDecimal exactPence = BigDecimal.valueOf(pence).multiply(factor);
        return new Money(exactPence.setScale(0, RoundingMode.HALF_EVEN).longValueExact());
    }

    /** Splits into equal parts, rounded down to the penny: what you can safely spend per day. */
    public Money dividedBy(int parts) {
        if (parts <= 0) {
            throw new IllegalArgumentException("Cannot divide money into " + parts + " parts");
        }
        return new Money(Math.floorDiv(pence, parts));
    }

    public Money negate() {
        return new Money(Math.negateExact(pence));
    }

    public boolean isNegative() {
        return pence < 0;
    }

    public boolean isPositive() {
        return pence > 0;
    }

    public boolean isZero() {
        return pence == 0;
    }

    public boolean isLessThan(Money other) {
        return pence < other.pence;
    }

    public boolean isGreaterThan(Money other) {
        return pence > other.pence;
    }

    public BigDecimal asPounds() {
        return BigDecimal.valueOf(pence, 2);
    }

    /** "1.25" or "-0.50". This is how amounts travel in JSON, where a £ sign would get in the way. */
    @JsonValue
    public String toPlainString() {
        return asPounds().toPlainString();
    }

    @Override
    public int compareTo(Money other) {
        return Long.compare(pence, other.pence);
    }

    /** "£1.25" or "-£0.50": for sentences people read. */
    @Override
    public String toString() {
        return pence < 0
                ? "-£" + asPounds().negate().toPlainString()
                : "£" + asPounds().toPlainString();
    }
}
