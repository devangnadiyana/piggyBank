package uk.piggybank.spending;

import uk.piggybank.money.Money;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * One week of spending, Monday to Sunday.
 *
 * @param foodBudget      null when no budget is set; then foodLeft and foodPerDayLeft are null too
 * @param daysLeft        days left in the week counting today; 0 for a past week
 * @param foodPerDayLeft  what can be spent on food each remaining day and still keep to budget
 */
public record WeekSummary(LocalDate weekStart, LocalDate weekEnd,
                          Money food, Money transport, Money other, Money total,
                          Money foodBudget, Money foodLeft, int daysLeft, Money foodPerDayLeft) {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK);

    /** One short paragraph for the agent and the morning briefing. */
    public String describe() {
        StringBuilder text = new StringBuilder("Week of ").append(weekStart.format(DAY)).append(": ");
        if (foodBudget == null) {
            text.append(food).append(" spent on food (no weekly food budget set).");
        } else if (foodLeft.isNegative()) {
            text.append(food).append(" spent on food, which is ").append(foodLeft.negate())
                    .append(" over the ").append(foodBudget).append(" budget.");
        } else {
            text.append(food).append(" spent on food of the ").append(foodBudget).append(" budget, ")
                    .append(foodLeft).append(" left");
            if (daysLeft > 0 && foodPerDayLeft != null) {
                text.append(" for ").append(daysLeft).append(daysLeft == 1 ? " day" : " days")
                        .append(" (").append(foodPerDayLeft).append(" a day)");
            }
            text.append('.');
        }
        text.append(" Transport ").append(transport).append("; other ").append(other).append('.');
        return text.toString();
    }
}
