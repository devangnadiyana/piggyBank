package uk.piggybank.finance;

import uk.piggybank.money.Money;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Everything a {@link FinanceSource} read about a person's money at one moment: balances,
 * logged spending, regular payments and savings goals.
 *
 * @param problems rows that could not be used, in plain English ("Spending: 'Lunch' has no
 *                 amount, so it was left out."), so the person can fix them at the source
 */
public record FinanceSnapshot(List<AccountRow> accounts, List<SpendRow> spends, List<RegularRow> regulars,
                              List<GoalRow> goals, List<String> problems) {

    public static final FinanceSnapshot EMPTY = new FinanceSnapshot(List.of(), List.of(), List.of(), List.of(), List.of());

    /**
     * @param sourceId  the row's id where it came from (a Notion page id), so a row is never stored twice
     * @param balance   for a credit card, the amount owed
     * @param updatedAt when the balance was last changed at the source, to warn when it is old
     */
    public record AccountRow(String sourceId, String name, FinanceAccountKind kind, Money balance, Instant updatedAt) {
    }

    /** One logged spend. A negative amount is a refund. */
    public record SpendRow(String sourceId, String description, Money amount, LocalDate spentOn, String category) {
    }

    /** Money that repeats: pay or a loan coming in, rent or a subscription going out. */
    public record RegularRow(String sourceId, String name, Money amount, Direction direction, Frequency every,
                             LocalDate nextOn) {
    }

    /** @param dueOn null when the goal has no deadline */
    public record GoalRow(String sourceId, String name, Money target, Money saved, LocalDate dueOn) {
    }

    public int rows() {
        return accounts.size() + spends.size() + regulars.size() + goals.size();
    }
}
