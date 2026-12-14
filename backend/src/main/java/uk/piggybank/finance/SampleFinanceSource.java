package uk.piggybank.finance;

import uk.piggybank.money.Money;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * A made-up but realistic money page, dated around today, for running offline: on a laptop
 * without Notion, and in the tests. Same day, same numbers, so tests can rely on its shape.
 *
 * It includes a spend of £6.24 at Tesco today, which is exactly the offline sample receipt, so
 * matching a receipt with a logged spend can be seen working.
 */
public class SampleFinanceSource implements FinanceSource {

    private final Clock clock;

    public SampleFinanceSource(Clock clock) {
        this.clock = clock;
    }

    @Override
    public String name() {
        return "sample";
    }

    @Override
    public FinanceSnapshot read() {
        LocalDate today = LocalDate.now(clock);
        Instant now = clock.instant();

        List<FinanceSnapshot.AccountRow> accounts = List.of(
                new FinanceSnapshot.AccountRow("sample-current", "Current account", FinanceAccountKind.CURRENT,
                        Money.parse("412.60"), now.minus(Duration.ofDays(1))),
                new FinanceSnapshot.AccountRow("sample-savings", "Savings", FinanceAccountKind.SAVINGS,
                        Money.parse("850.00"), now.minus(Duration.ofDays(3))),
                new FinanceSnapshot.AccountRow("sample-card", "Credit card", FinanceAccountKind.CREDIT_CARD,
                        Money.parse("64.30"), now.minus(Duration.ofDays(2))));

        List<FinanceSnapshot.RegularRow> regulars = List.of(
                regular("sample-pay", "Pay", "1450.00", Direction.IN, nextDayOfMonth(today, 28)),
                regular("sample-rent", "Rent", "575.00", Direction.OUT, nextDayOfMonth(today, 1)),
                regular("sample-phone", "Phone", "15.00", Direction.OUT, nextDayOfMonth(today, 12)),
                regular("sample-broadband", "Broadband", "24.99", Direction.OUT, nextDayOfMonth(today, 5)),
                regular("sample-music", "Music subscription", "11.99", Direction.OUT, nextDayOfMonth(today, 20)));

        List<FinanceSnapshot.GoalRow> goals = List.of(
                new FinanceSnapshot.GoalRow("sample-emergency", "Emergency fund", Money.parse("1000.00"),
                        Money.parse("850.00"), null),
                new FinanceSnapshot.GoalRow("sample-holiday", "Holiday", Money.parse("400.00"),
                        Money.parse("120.00"), today.plusDays(120)));

        return new FinanceSnapshot(accounts, spends(today), regulars, goals, List.of());
    }

    /** Eight weeks of everyday spending. Eating out has crept up in the last four weeks. */
    private static List<FinanceSnapshot.SpendRow> spends(LocalDate today) {
        String[] groceries = {"18.40", "12.75", "22.10"};
        List<FinanceSnapshot.SpendRow> spends = new ArrayList<>();
        spends.add(spend("sample-tesco-today", "Tesco", "6.24", today, "Groceries"));
        for (int daysAgo = 0; daysAgo < 56; daysAgo++) {
            LocalDate day = today.minusDays(daysAgo);
            DayOfWeek weekday = day.getDayOfWeek();
            String id = "sample-" + day + "-";
            if (daysAgo % 3 == 1) {
                spends.add(spend(id + "food", "Supermarket", groceries[daysAgo / 3 % 3], day, "Groceries"));
            }
            if (weekday.getValue() <= 5) {
                spends.add(spend(id + "bus", "Bus", "2.00", day, "Transport"));
            }
            boolean recent = daysAgo < 28;
            if (weekday == DayOfWeek.FRIDAY) {
                spends.add(spend(id + "out", recent ? "Pizza with friends" : "Lunch out", recent ? "13.50" : "11.50", day, "Eating out"));
            }
            if (weekday == DayOfWeek.SATURDAY) {
                spends.add(spend(id + "fun", "Cinema", "15.00", day, "Fun"));
                if (recent) {
                    spends.add(spend(id + "coffee", "Coffee and cake", "9.80", day, "Eating out"));
                }
            }
            if (daysAgo % 14 == 6) {
                spends.add(spend(id + "shop", "Clothes", "24.99", day, "Shopping"));
            }
        }
        return spends;
    }

    private static FinanceSnapshot.SpendRow spend(String id, String what, String amount, LocalDate day, String category) {
        return new FinanceSnapshot.SpendRow(id, what, Money.parse(amount), day, category);
    }

    private static FinanceSnapshot.RegularRow regular(String id, String name, String amount, Direction direction, LocalDate next) {
        return new FinanceSnapshot.RegularRow(id, name, Money.parse(amount), direction, Frequency.MONTH, next);
    }

    /** The next date, after today, that falls on this day of the month. */
    static LocalDate nextDayOfMonth(LocalDate today, int dayOfMonth) {
        LocalDate date = today.withDayOfMonth(Math.min(dayOfMonth, today.lengthOfMonth()));
        return date.isAfter(today) ? date : date.plusMonths(1).withDayOfMonth(Math.min(dayOfMonth, date.plusMonths(1).lengthOfMonth()));
    }
}
