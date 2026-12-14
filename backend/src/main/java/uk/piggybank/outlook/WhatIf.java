package uk.piggybank.outlook;

import uk.piggybank.money.Money;

import java.util.ArrayList;
import java.util.List;

/** The outlook before and after a change, such as cutting a category or a one-off spend. */
public record WhatIf(String change, Outlook before, Outlook after) {

    public String describe() {
        List<String> lines = new ArrayList<>();
        lines.add("What if: " + change + ".");
        Money weekBefore = before.spending().perWeek();
        Money weekAfter = after.spending().perWeek();
        if (!weekBefore.equals(weekAfter)) {
            Money saving = weekBefore.minus(weekAfter);
            lines.add("Everyday spending goes from " + weekBefore + " to " + weekAfter + " a week: " + saving
                    + " a week, " + saving.times(52) + " a year.");
        }
        if (before.balances().known()) {
            String until = after.untilPay().payday() != null ? "pay" : "the end of the period";
            if (!before.untilPay().safeToSpend().equals(after.untilPay().safeToSpend())) {
                lines.add("Safe to spend until " + until + ": " + before.untilPay().safeToSpend() + " now, "
                        + after.untilPay().safeToSpend() + " after.");
            }
            if (before.spending().known()) {
                lines.add("Left over before " + until + " at the usual pace: " + leftOver(before.untilPay().spare()) + " now, "
                        + leftOver(after.untilPay().spare()) + " after.");
            }
            lines.add("In " + after.projection().days() / 7 + " weeks you would have " + after.projection().endBalance()
                    + " instead of " + before.projection().endBalance() + ".");
            if (after.projection().runsOutOn() != null) {
                lines.add("Money would run out around " + Days.say(after.projection().runsOutOn(), after.today())
                        + (before.projection().runsOutOn() == null ? ", where it does not run out now." : "."));
            } else if (before.projection().runsOutOn() != null) {
                lines.add("Money would no longer run out in the next " + after.projection().days() / 7 + " weeks.");
            }
        }
        for (int i = 0; i < after.goals().size() && i < before.goals().size(); i++) {
            Outlook.GoalProgress was = before.goals().get(i);
            Outlook.GoalProgress now = after.goals().get(i);
            if (was.status() != now.status()) {
                lines.add("'" + now.name() + "' would be " + say(now.status()) + " instead of " + say(was.status()) + ".");
            }
        }
        return String.join("\n", lines);
    }

    private static String leftOver(Money spare) {
        return spare.isNegative() ? spare.negate() + " short" : spare + " spare";
    }

    private static String say(Outlook.GoalStatus status) {
        return switch (status) {
            case REACHED -> "reached";
            case ON_TRACK -> "on track";
            case BEHIND -> "behind";
            case NOT_SAVING -> "not growing";
        };
    }
}
