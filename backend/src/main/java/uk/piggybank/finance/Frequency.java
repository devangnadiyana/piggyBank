package uk.piggybank.finance;

import uk.piggybank.money.Money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** How often a regular payment repeats. */
public enum Frequency {
    WEEK(ChronoUnit.WEEKS, 1, 52),
    TWO_WEEKS(ChronoUnit.WEEKS, 2, 26),
    FOUR_WEEKS(ChronoUnit.WEEKS, 4, 13),
    MONTH(ChronoUnit.MONTHS, 1, 12),
    QUARTER(ChronoUnit.MONTHS, 3, 4),
    YEAR(ChronoUnit.YEARS, 1, 1);

    private static final BigDecimal WEEKS_IN_A_YEAR = BigDecimal.valueOf(52);

    private final ChronoUnit unit;
    private final int step;
    private final int timesAYear;

    Frequency(ChronoUnit unit, int step, int timesAYear) {
        this.unit = unit;
        this.step = step;
        this.timesAYear = timesAYear;
    }

    /**
     * The n-th date after the first one. Always counted from the first date, never from the
     * previous one: a payment on 31 January then falls on 28 February and 31 March, instead of
     * drifting to the 28th for good.
     */
    public LocalDate nth(LocalDate first, int n) {
        return first.plus((long) step * n, unit);
    }

    /** Every date of the payment from {@code from} to {@code to}, both included. */
    public List<LocalDate> datesBetween(LocalDate first, LocalDate from, LocalDate to) {
        List<LocalDate> dates = new ArrayList<>();
        for (int n = 0; ; n++) {
            LocalDate date = nth(first, n);
            if (date.isAfter(to)) {
                return dates;
            }
            if (!date.isBefore(from)) {
                dates.add(date);
            }
        }
    }

    /** The same amount spread evenly over a week: £120 a month is £27.69 a week. */
    public Money perWeek(Money amount) {
        return amount.times(BigDecimal.valueOf(timesAYear).divide(WEEKS_IN_A_YEAR, 10, RoundingMode.HALF_EVEN));
    }

    /** "every month", for sentences. */
    public String describe() {
        return switch (this) {
            case WEEK -> "every week";
            case TWO_WEEKS -> "every 2 weeks";
            case FOUR_WEEKS -> "every 4 weeks";
            case MONTH -> "every month";
            case QUARTER -> "every 3 months";
            case YEAR -> "every year";
        };
    }

    /**
     * Reads what a person typed in Notion: "Month", "monthly", "2 weeks", "fortnightly", "Year"...
     *
     * @return null when the words are not a frequency piggyBank knows
     */
    public static Frequency parse(String text) {
        String words = text == null ? "" : text.strip().toLowerCase(Locale.ROOT).replace("every", "").strip();
        if (words.isEmpty()) {
            return null;
        }
        if (words.contains("fortnight") || words.startsWith("2 week") || words.startsWith("two week")) {
            return TWO_WEEKS;
        }
        if (words.startsWith("4 week") || words.startsWith("four week") || words.startsWith("4-week")) {
            return FOUR_WEEKS;
        }
        if (words.startsWith("week")) {
            return WEEK;
        }
        if (words.startsWith("quarter") || words.startsWith("3 month") || words.startsWith("three month")) {
            return QUARTER;
        }
        if (words.startsWith("month")) {
            return MONTH;
        }
        if (words.startsWith("year") || words.startsWith("annual")) {
            return YEAR;
        }
        return null;
    }
}
