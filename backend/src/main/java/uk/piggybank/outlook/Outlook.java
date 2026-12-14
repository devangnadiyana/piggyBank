package uk.piggybank.outlook;

import uk.piggybank.finance.Direction;
import uk.piggybank.money.Money;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Where a person's money is heading: what they have, how fast they spend, what is safe to spend
 * until payday, how the next eight weeks look, their goals, where to cut back, and heads-ups.
 *
 * Every number is worked out by {@link OutlookCalculator} from their own data. The agent and the
 * morning briefing only put these numbers into words.
 */
public record Outlook(LocalDate today,
                      Balances balances,
                      Spending spending,
                      ThisWeek thisWeek,
                      UntilPay untilPay,
                      Projection projection,
                      Weekly weekly,
                      List<Payment> comingUp,
                      List<Payment> regularCosts,
                      List<GoalProgress> goals,
                      List<Cutback> cutbacks,
                      List<HeadsUp> headsUps) {

    /**
     * @param spendable          current accounts and cash, minus what is owed on cards
     * @param notUpdatedRecently accounts whose balance has not been touched for over a week
     */
    public record Balances(boolean known, Money spendable, Money savings, Money owedOnCards, List<String> notUpdatedRecently) {
    }

    /** @param changePercent against the four weeks before; null when there is no earlier spending to compare */
    public record CategoryTrend(String category, Money perWeek, Money previousPerWeek, Integer changePercent) {
    }

    /**
     * Everyday spending: everything except bills, which are planned from the regular payments.
     *
     * @param daysCounted     how many days the weekly rate is based on (up to 28)
     * @param previousPerWeek the rate in the four weeks before; null when there is no spending that far back
     */
    public record Spending(boolean known, int daysCounted, Money perWeek, Money previousPerWeek, List<CategoryTrend> categories) {
    }

    /** Monday to Sunday. Expected = spent so far plus the usual daily rate for the days left. */
    public record ThisWeek(LocalDate from, LocalDate to, Money spentSoFar, Money expectedByEnd, Money billsStillToCome) {
    }

    /**
     * Until the day before the next pay, or the next four weeks if no pay is set up.
     *
     * @param safeToSpend   money minus bills due in the period minus the cushion; negative when short
     * @param usualSpending what everyday spending at the usual rate would come to in the period
     * @param spare         safe to spend minus usual spending: negative means spending must slow down
     */
    public record UntilPay(LocalDate payday, LocalDate lastDay, int days, Money billsBefore, Money cushion,
                           Money safeToSpend, Money safePerDay, Money usualSpending, Money spare) {
    }

    /** The balance day by day for the next eight weeks, at the usual rate, with every regular payment. */
    public record Projection(int days, Money lowest, LocalDate lowestOn, LocalDate runsOutOn, Money endBalance, LocalDate endOn) {
    }

    /** An average week. Regular payments are spread evenly: £120 a month is £27.69 a week. */
    public record Weekly(Money income, Money bills, Money everyday, Money net) {
    }

    /** A regular payment on a date. {@code every} is filled in for the list of regular costs. */
    public record Payment(String name, Money amount, Direction direction, LocalDate on, String every) {
    }

    public enum GoalStatus {
        REACHED,
        ON_TRACK,
        BEHIND,
        NOT_SAVING
    }

    /**
     * @param neededPerWeek  what reaching the target by its date takes; null without a date
     * @param reachedAround  when it would be reached at the current weekly surplus; null when there is none
     */
    public record GoalProgress(String name, Money target, Money saved, Money remaining, LocalDate dueOn,
                               Money neededPerWeek, LocalDate reachedAround, GoalStatus status) {
    }

    public record Cutback(String category, Money perWeek, int percent, Money savingPerWeek, Money savingPerYear) {
    }

    public enum HeadsUpKind {
        NO_BALANCES,
        NO_SPENDING,
        RUNS_OUT,
        LOW_BEFORE_PAY,
        OVER_PACE,
        GOAL_BEHIND,
        RISING,
        NOT_UPDATED,
        SPARE
    }

    public record HeadsUp(HeadsUpKind kind, String text) {
    }

    /** The whole picture in plain lines, for the agent to answer from. */
    public String describe() {
        List<String> lines = new ArrayList<>();
        if (balances.known()) {
            String owed = balances.owedOnCards().isPositive() ? " (after " + balances.owedOnCards() + " owed on cards)" : "";
            lines.add("Money to spend: " + balances.spendable() + owed + ". Savings: " + balances.savings() + ".");
        }
        if (spending.known()) {
            String before = spending.previousPerWeek() == null ? "" : " (" + spending.previousPerWeek() + " a week in the 4 weeks before)";
            lines.add("Everyday spending, not counting bills: " + spending.perWeek() + " a week, from the last "
                    + Days.length(spending.daysCounted()) + before + ".");
            if (!spending.categories().isEmpty()) {
                lines.add("Biggest each week: " + spending.categories().stream().limit(3)
                        .map(trend -> trend.category() + " " + trend.perWeek())
                        .collect(Collectors.joining(", ")) + ".");
            }
            String bills = thisWeek.billsStillToCome().isPositive() ? ", plus " + thisWeek.billsStillToCome() + " of bills still to come" : "";
            lines.add("This week (" + say(thisWeek.from()) + " to " + say(thisWeek.to()) + "): " + thisWeek.spentSoFar()
                    + " spent so far, about " + thisWeek.expectedByEnd() + " by " + say(thisWeek.to()) + bills + ".");
        }
        if (balances.known()) {
            lines.add(untilPayLine());
            String runsOut = projection.runsOutOn() == null
                    ? " Money does not run out at this pace."
                    : " At this pace money runs out around " + say(projection.runsOutOn()) + ".";
            lines.add("Next " + projection.days() / 7 + " weeks: lowest balance " + projection.lowest() + " on "
                    + say(projection.lowestOn()) + ", and " + projection.endBalance() + " by " + say(projection.endOn()) + "." + runsOut);
        }
        if (!comingUp.isEmpty()) {
            lines.add("Coming up: " + comingUp.stream().limit(5)
                    .map(payment -> payment.name() + " " + payment.amount() + (payment.direction() == Direction.IN ? " in" : " out")
                            + " on " + say(payment.on()))
                    .collect(Collectors.joining("; ")) + ".");
        }
        if (weekly.income().isPositive() || weekly.bills().isPositive()) {
            String net = weekly.net().isNegative()
                    ? weekly.net().negate() + " more going out than coming in"
                    : weekly.net() + " left over";
            lines.add("An average week: " + weekly.income() + " in, " + weekly.bills() + " on bills and "
                    + weekly.everyday() + " everyday spending, so " + net + ".");
        }
        goals.forEach(goal -> lines.add(goalLine(goal)));
        headsUps.forEach(headsUp -> lines.add("Heads-up: " + headsUp.text()));
        if (lines.isEmpty()) {
            lines.add("There is no money data yet. Add balances, spending, and pay and bills to the money page in Notion.");
        }
        return String.join("\n", lines);
    }

    /** Where the money goes, and where cutting back would help most. */
    public String describeCutbacks() {
        List<String> lines = new ArrayList<>();
        if (!spending.known()) {
            return "There is no spending logged yet, so there is nothing to cut back on. Log spending in the Spending table in Notion.";
        }
        lines.add("Where everyday money goes each week (last " + Days.length(spending.daysCounted()) + "): "
                + spending.categories().stream()
                .map(trend -> trend.category() + " " + trend.perWeek() + change(trend))
                .collect(Collectors.joining(", ")) + ".");
        for (Cutback cutback : cutbacks) {
            lines.add("Cutting " + cutback.category() + " by " + cutback.percent() + "% would save about "
                    + cutback.savingPerWeek() + " a week, " + cutback.savingPerYear() + " a year.");
        }
        if (!regularCosts.isEmpty()) {
            lines.add("Regular costs, worth checking you still need: " + regularCosts.stream()
                    .map(payment -> payment.name() + " " + payment.amount() + " " + payment.every())
                    .collect(Collectors.joining(", ")) + ".");
        }
        return String.join("\n", lines);
    }

    /** The safe-to-spend sentence, also used by the morning briefing. */
    public String untilPayLine() {
        String until = untilPay.payday() != null
                ? "pay on " + say(untilPay.payday())
                : say(untilPay.lastDay()) + " (no pay is set up)";
        if (!untilPay.safeToSpend().isPositive()) {
            return "Safe to spend until " + until + ": nothing. Bills of " + untilPay.billsBefore()
                    + " are due and the cushion is " + untilPay.cushion() + ".";
        }
        String line = "Safe to spend until " + until + ": " + untilPay.safeToSpend() + ", about "
                + untilPay.safePerDay() + " a day, keeping a " + untilPay.cushion() + " cushion.";
        if (!spending.known()) {
            return line;
        }
        return line + (untilPay.spare().isNegative()
                ? " Usual spending would be " + untilPay.usualSpending() + ", " + untilPay.spare().negate() + " more than that."
                : " Usual spending would be " + untilPay.usualSpending() + ", leaving " + untilPay.spare() + " spare.");
    }

    private String goalLine(GoalProgress goal) {
        String name = "Goal '" + goal.name() + "': ";
        if (goal.status() == GoalStatus.REACHED) {
            return name + "reached (" + goal.saved() + " of " + goal.target() + ").";
        }
        String progress = goal.saved() + " of " + goal.target();
        if (goal.dueOn() != null) {
            String pace = goal.status() == GoalStatus.ON_TRACK ? "on track" : "behind";
            return name + progress + " by " + say(goal.dueOn()) + ". It needs " + goal.neededPerWeek() + " a week: " + pace + ".";
        }
        return name + progress + (goal.reachedAround() != null
                ? ". At the current weekly surplus it is reached around " + say(goal.reachedAround()) + "."
                : ". Nothing is left over each week to put towards it at the moment.");
    }

    private static String change(CategoryTrend trend) {
        if (trend.changePercent() == null || trend.changePercent() == 0) {
            return "";
        }
        return trend.changePercent() > 0 ? " (up " + trend.changePercent() + "%)" : " (down " + -trend.changePercent() + "%)";
    }

    private String say(LocalDate date) {
        return Days.say(date, today);
    }
}
