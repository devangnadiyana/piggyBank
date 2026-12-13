package uk.piggybank.spending;

import org.junit.jupiter.api.Test;
import uk.piggybank.money.Money;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class WeekSummaryTest {

    private static final LocalDate MONDAY = LocalDate.of(2026, 12, 7);

    private static WeekSummary week(String food, String budget, String left, int daysLeft, String perDay) {
        return new WeekSummary(MONDAY, MONDAY.plusDays(6), Money.parse(food), Money.parse("12.00"), Money.parse("3.50"),
                Money.parse(food).plus(Money.parse("15.50")),
                budget == null ? null : Money.parse(budget), left == null ? null : Money.parse(left),
                daysLeft, perDay == null ? null : Money.parse(perDay));
    }

    @Test
    void underBudgetItSaysWhatIsLeftPerDay() {
        assertThat(week("42.10", "60.00", "17.90", 3, "5.96").describe()).isEqualTo(
                "Week of Mon 7 Dec: £42.10 spent on food of the £60.00 budget, £17.90 left for 3 days (£5.96 a day)."
                        + " Transport £12.00; other £3.50.");
    }

    @Test
    void overBudgetItSaysByHowMuch() {
        assertThat(week("65.00", "60.00", "-5.00", 2, null).describe())
                .startsWith("Week of Mon 7 Dec: £65.00 spent on food, which is £5.00 over the £60.00 budget.");
    }

    @Test
    void withoutABudgetItSaysSo() {
        assertThat(week("20.00", null, null, 4, null).describe()).contains("no weekly food budget set");
    }

    @Test
    void oneDayLeftIsSingular() {
        assertThat(week("50.00", "60.00", "10.00", 1, "10.00").describe()).contains("left for 1 day (£10.00 a day)");
    }
}
