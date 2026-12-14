package uk.piggybank.outlook;

import org.junit.jupiter.api.Test;
import uk.piggybank.config.TimeConfig;
import uk.piggybank.finance.Direction;
import uk.piggybank.finance.FinanceAccountKind;
import uk.piggybank.finance.FinanceSnapshot;
import uk.piggybank.finance.Frequency;
import uk.piggybank.money.Money;
import uk.piggybank.spending.LedgerEntry;
import uk.piggybank.spending.SpendKind;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Every rule of the outlook, with numbers small enough to check by hand. Today is Monday
 * 14 December 2026 throughout.
 */
class OutlookCalculatorTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 14);
    private static final Instant RECENTLY = TODAY.atStartOfDay(TimeConfig.UK).toInstant();

    private final OutlookCalculator calculator = new OutlookCalculator();

    @Test
    void moneyToSpendIsCurrentAccountsAndCashLessCardsWithSavingsKeptApart() {
        Outlook outlook = calculator.calculate(inputs(List.of(
                account("Current account", FinanceAccountKind.CURRENT, "400.00"),
                account("Wallet", FinanceAccountKind.CASH, "20.00"),
                account("Card", FinanceAccountKind.CREDIT_CARD, "70.00"),
                account("ISA", FinanceAccountKind.SAVINGS, "1000.00")), List.of(), List.of(), List.of()));

        assertThat(outlook.balances().known()).isTrue();
        assertThat(outlook.balances().spendable()).isEqualTo(money("350.00"));
        assertThat(outlook.balances().owedOnCards()).isEqualTo(money("70.00"));
        assertThat(outlook.balances().savings()).isEqualTo(money("1000.00"));
        assertThat(outlook.balances().notUpdatedRecently()).isEmpty();
    }

    @Test
    void theEverydayRateIsTheLast28DaysAndLeavesBillsOut() {
        List<LedgerEntry> spends = new ArrayList<>(daily("14.00", "Groceries", 28));
        spends.add(spend(3, "500.00", "Rent"));

        Outlook outlook = calculator.calculate(inputs(List.of(), spends, List.of(), List.of()));

        assertThat(outlook.spending().perWeek()).isEqualTo(money("98.00"));
        assertThat(outlook.spending().daysCounted()).isEqualTo(28);
        assertThat(outlook.spending().categories()).extracting(Outlook.CategoryTrend::category).containsExactly("Groceries");
    }

    @Test
    void aNewerLogIsAveragedOverTheDaysItCovers() {
        Outlook outlook = calculator.calculate(inputs(List.of(), daily("10.00", "Groceries", 7), List.of(), List.of()));

        assertThat(outlook.spending().perWeek()).isEqualTo(money("70.00"));
        assertThat(outlook.spending().daysCounted()).isEqualTo(7);
        assertThat(outlook.spending().previousPerWeek()).isNull();
    }

    @Test
    void eachCategoryIsComparedWithTheFourWeeksBeforeAndARiseIsFlagged() {
        List<LedgerEntry> spends = new ArrayList<>();
        for (int daysAgo : new int[]{0, 7, 14, 21}) {
            spends.add(spend(daysAgo, "20.00", "Eating out"));
        }
        for (int daysAgo : new int[]{34, 41, 48, 55}) {
            spends.add(spend(daysAgo, "10.00", "Eating out"));
        }

        Outlook outlook = calculator.calculate(inputs(List.of(), spends, List.of(), List.of()));

        assertThat(outlook.spending().categories()).singleElement().satisfies(trend -> {
            assertThat(trend.perWeek()).isEqualTo(money("20.00"));
            assertThat(trend.previousPerWeek()).isEqualTo(money("10.00"));
            assertThat(trend.changePercent()).isEqualTo(100);
        });
        assertThat(texts(outlook, Outlook.HeadsUpKind.RISING))
                .containsExactly("Eating out is up 100% on the four weeks before: £20.00 a week, was £10.00.");
    }

    @Test
    void thisWeekIsWhatIsSpentSoFarPlusTheUsualRateForTheDaysLeft() {
        Outlook outlook = calculator.calculate(inputs(List.of(), daily("10.00", "Groceries", 28), List.of(), List.of()));

        assertThat(outlook.thisWeek().from()).isEqualTo(TODAY);
        assertThat(outlook.thisWeek().to()).isEqualTo(LocalDate.of(2026, 12, 20));
        assertThat(outlook.thisWeek().spentSoFar()).isEqualTo(money("10.00"));
        assertThat(outlook.thisWeek().expectedByEnd()).isEqualTo(money("70.00"));
    }

    @Test
    void safeToSpendUntilPayLeavesTheBillsDueBeforeItAndTheCushionAside() {
        Outlook outlook = calculator.calculate(inputs(
                List.of(account("Current account", FinanceAccountKind.CURRENT, "500.00")),
                daily("10.00", "Groceries", 28),
                List.of(regular("Rent", "300.00", Direction.OUT, TODAY.plusDays(5)),
                        regular("Pay", "1000.00", Direction.IN, TODAY.plusDays(10)),
                        regular("Phone", "20.00", Direction.OUT, TODAY.plusDays(20))),
                List.of()));

        Outlook.UntilPay untilPay = outlook.untilPay();
        assertThat(untilPay.payday()).isEqualTo(LocalDate.of(2026, 12, 24));
        assertThat(untilPay.days()).isEqualTo(10);
        assertThat(untilPay.billsBefore()).isEqualTo(money("300.00"));
        assertThat(untilPay.safeToSpend()).isEqualTo(money("150.00"));
        assertThat(untilPay.safePerDay()).isEqualTo(money("15.00"));
        assertThat(untilPay.usualSpending()).isEqualTo(money("100.00"));
        assertThat(untilPay.spare()).isEqualTo(money("50.00"));
        assertThat(outlook.untilPayLine()).isEqualTo("Safe to spend until pay on Thu 24 Dec: £150.00, about £15.00 a day, "
                + "keeping a £50.00 cushion. Usual spending would be £100.00, leaving £50.00 spare.");
    }

    @Test
    void payDueTodayIsTakenToBeInTheBalanceAlreadyButABillDueTodayIsStillToCome() {
        Outlook outlook = calculator.calculate(inputs(
                List.of(account("Current account", FinanceAccountKind.CURRENT, "500.00")),
                List.of(),
                List.of(regular("Pay", "1000.00", Direction.IN, TODAY), regular("Rent", "300.00", Direction.OUT, TODAY)),
                List.of()));

        assertThat(outlook.untilPay().payday()).isEqualTo(LocalDate.of(2027, 1, 14));
        assertThat(outlook.untilPay().billsBefore()).isEqualTo(money("300.00"));
        assertThat(outlook.projection().lowest()).isEqualTo(money("200.00"));
    }

    @Test
    void aRegularPaymentWithAnOldNextDateMovesOnToItsNextDate() {
        Outlook outlook = calculator.calculate(inputs(List.of(), List.of(),
                List.of(regular("Rent", "300.00", Direction.OUT, LocalDate.of(2026, 11, 24))), List.of()));

        assertThat(outlook.comingUp()).singleElement().satisfies(payment -> {
            assertThat(payment.on()).isEqualTo(LocalDate.of(2026, 12, 24));
            assertThat(payment.name()).isEqualTo("Rent");
        });
    }

    @Test
    void theProjectionFindsTheLowestPointAndWhenMoneyRunsOut() {
        Outlook outlook = calculator.calculate(inputs(
                List.of(account("Current account", FinanceAccountKind.CURRENT, "100.00")),
                daily("10.00", "Groceries", 28), List.of(), List.of()));

        Outlook.Projection projection = outlook.projection();
        assertThat(projection.runsOutOn()).isEqualTo(LocalDate.of(2026, 12, 25));
        assertThat(projection.endBalance()).isEqualTo(money("-460.00"));
        assertThat(projection.lowest()).isEqualTo(money("-460.00"));
        assertThat(projection.lowestOn()).isEqualTo(LocalDate.of(2027, 2, 8));
        assertThat(texts(outlook, Outlook.HeadsUpKind.RUNS_OUT))
                .containsExactly("At this pace your money runs out around Fri 25 Dec, in 11 days.");
        // With no pay set up, "until pay" is the next four weeks.
        assertThat(outlook.untilPay().payday()).isNull();
        assertThat(outlook.untilPay().days()).isEqualTo(28);
        assertThat(texts(outlook, Outlook.HeadsUpKind.OVER_PACE)).containsExactly("At your usual pace you would spend £280.00 "
                + "before Sun 10 Jan 2027, but only £50.00 is safe to spend. Aim for about £1.78 a day.");
    }

    @Test
    void spendingFasterThanIsSafeAndALowPointBeforePayAreBothFlagged() {
        Outlook outlook = calculator.calculate(inputs(
                List.of(account("Current account", FinanceAccountKind.CURRENT, "200.00")),
                daily("20.00", "Groceries", 28),
                List.of(regular("Pay", "1000.00", Direction.IN, TODAY.plusDays(10))),
                List.of()));

        assertThat(outlook.projection().runsOutOn()).isNull();
        assertThat(outlook.headsUps()).extracting(Outlook.HeadsUp::text).containsExactly(
                "Your balance gets down to £20.00 on Wed 23 Dec, before pay on Thu 24 Dec.",
                "At your usual pace you would spend £200.00 before pay on Thu 24 Dec, but only £150.00 is safe to spend. "
                        + "Aim for about £15.00 a day.");
    }

    @Test
    void anAverageWeekSpreadsRegularPaymentsEvenly() {
        Outlook outlook = calculator.calculate(inputs(List.of(), daily("10.00", "Groceries", 28),
                List.of(regular("Pay", "1300.00", Direction.IN, TODAY.plusDays(3)),
                        regular("Rent", "520.00", Direction.OUT, TODAY.plusDays(5))),
                List.of()));

        assertThat(outlook.weekly()).isEqualTo(new Outlook.Weekly(money("300.00"), money("120.00"), money("70.00"), money("110.00")));
    }

    @Test
    void goalsSayWhatTheyNeedEachWeekAndWhetherEnoughIsLeftOver() {
        Outlook outlook = calculator.calculate(inputs(List.of(), daily("10.00", "Groceries", 28),
                List.of(regular("Pay", "1300.00", Direction.IN, TODAY.plusDays(3)),
                        regular("Rent", "520.00", Direction.OUT, TODAY.plusDays(5))),
                List.of(goal("Holiday", "400.00", "100.00", TODAY.plusDays(70)),
                        goal("Car", "5000.00", "0.00", TODAY.plusDays(14)),
                        goal("Emergency fund", "1000.00", "1000.00", null),
                        goal("Rainy day", "550.00", "0.00", null))));

        assertThat(outlook.goals()).extracting(Outlook.GoalProgress::status).containsExactly(
                Outlook.GoalStatus.ON_TRACK, Outlook.GoalStatus.BEHIND, Outlook.GoalStatus.REACHED, Outlook.GoalStatus.ON_TRACK);
        assertThat(outlook.goals().get(0).neededPerWeek()).isEqualTo(money("30.00"));
        assertThat(outlook.goals().get(1).neededPerWeek()).isEqualTo(money("2500.00"));
        assertThat(outlook.goals().get(3).reachedAround()).isEqualTo(LocalDate.of(2027, 1, 18));
        assertThat(texts(outlook, Outlook.HeadsUpKind.GOAL_BEHIND)).containsExactly(
                "'Car' needs £2500.00 a week to reach £5000.00 by Mon 28 Dec, and about £110.00 is left over each week.");
    }

    @Test
    void cutbacksAreTheBiggestCategoriesWorthCutting() {
        List<LedgerEntry> spends = new ArrayList<>();
        for (int daysAgo : new int[]{6, 13, 20, 27}) {
            spends.add(spend(daysAgo, "40.00", "Groceries"));
            spends.add(spend(daysAgo, "20.00", "Eating out"));
            spends.add(spend(daysAgo, "10.00", "Fun"));
            spends.add(spend(daysAgo, "2.00", "Snacks"));
        }

        Outlook outlook = calculator.calculate(inputs(List.of(), spends,
                List.of(regular("Broadband", "24.99", Direction.OUT, TODAY.plusDays(9))), List.of()));

        assertThat(outlook.cutbacks()).extracting(Outlook.Cutback::category).containsExactly("Groceries", "Eating out", "Fun");
        assertThat(outlook.cutbacks().getFirst().savingPerWeek()).isEqualTo(money("10.00"));
        assertThat(outlook.cutbacks().getFirst().savingPerYear()).isEqualTo(money("520.00"));
        assertThat(outlook.describeCutbacks())
                .contains("Cutting Groceries by 25% would save about £10.00 a week, £520.00 a year.")
                .contains("Regular costs, worth checking you still need: Broadband £24.99 every month.");
    }

    @Test
    void aBalanceNotUpdatedForOverAWeekIsFlagged() {
        Outlook outlook = calculator.calculate(inputs(List.of(new FinanceSnapshot.AccountRow("a", "Current account",
                FinanceAccountKind.CURRENT, money("100.00"), TODAY.minusDays(10).atStartOfDay(TimeConfig.UK).toInstant())),
                List.of(), List.of(), List.of()));

        assertThat(outlook.balances().notUpdatedRecently()).containsExactly("Current account");
        assertThat(texts(outlook, Outlook.HeadsUpKind.NOT_UPDATED)).containsExactly("The balance of 'Current account' has "
                + "not been updated for over a week. Update it on your money page so the numbers stay right.");
    }

    @Test
    void moneyToSpareBeforePayIsPointedAtAGoal() {
        Outlook outlook = calculator.calculate(inputs(
                List.of(account("Current account", FinanceAccountKind.CURRENT, "1000.00")),
                daily("10.00", "Groceries", 28),
                List.of(regular("Pay", "1000.00", Direction.IN, TODAY.plusDays(7))),
                List.of(goal("Holiday", "400.00", "100.00", TODAY.plusDays(70)))));

        assertThat(texts(outlook, Outlook.HeadsUpKind.SPARE)).containsExactly("You have about £880.00 to spare before "
                + "pay on Mon 21 Dec. Putting some towards 'Holiday' would get you there sooner.");
    }

    @Test
    void withNothingOnTheMoneyPageItSaysWhatToAdd() {
        Outlook outlook = calculator.calculate(inputs(List.of(), List.of(), List.of(), List.of()));

        assertThat(outlook.headsUps()).extracting(Outlook.HeadsUp::kind)
                .containsExactly(Outlook.HeadsUpKind.NO_BALANCES, Outlook.HeadsUpKind.NO_SPENDING);
        assertThat(outlook.describe()).contains("Add your account balances");
    }

    @Test
    void whatIfCuttingACategoryShowsTheWeeklySaving() {
        List<LedgerEntry> spends = new ArrayList<>();
        for (int daysAgo : new int[]{6, 13, 20, 27}) {
            spends.add(spend(daysAgo, "20.00", "Eating out"));
            spends.add(spend(daysAgo, "40.00", "Groceries"));
        }

        WhatIf whatIf = calculator.whatIf(inputs(List.of(), spends, List.of(), List.of()), Adjustment.cut("eating out", 50));

        assertThat(whatIf.after().spending().perWeek()).isEqualTo(money("50.00"));
        assertThat(whatIf.describe()).contains("What if: cutting eating out by 50%.")
                .contains("Everyday spending goes from £60.00 to £50.00 a week: £10.00 a week, £520.00 a year.");
    }

    @Test
    void whatIfCuttingACategoryWithNoSpendingSaysWhichCategoriesThereAre() {
        assertThatThrownBy(() -> calculator.whatIf(inputs(List.of(), daily("10.00", "Groceries", 7), List.of(), List.of()),
                Adjustment.cut("Horses", 50)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("There is no spending in 'Horses' in the last four weeks. Categories with spending: Groceries.");
    }

    @Test
    void whatIfAOneOffSpendShowsWhatIsLeftToSpend() {
        WhatIf whatIf = calculator.whatIf(inputs(
                List.of(account("Current account", FinanceAccountKind.CURRENT, "300.00")),
                daily("10.00", "Groceries", 28),
                List.of(regular("Pay", "1000.00", Direction.IN, TODAY.plusDays(10))),
                List.of()), Adjustment.spend(money("200.00")));

        assertThat(whatIf.describe())
                .contains("Safe to spend until pay: £250.00 now, £50.00 after.")
                .contains("Left over before pay at the usual pace: £150.00 spare now, £50.00 short after.");
    }

    @Test
    void timeToSpendIsTheAmountOverTheUsualRateWithAndWithoutBills() {
        TimeToSpend result = calculator.timeToSpend(inputs(List.of(), daily("10.00", "Groceries", 28),
                List.of(regular("Rent", "520.00", Direction.OUT, TODAY.plusDays(5))), List.of()), money("500.00"));

        assertThat(result.everydayDays()).isEqualTo(50L);
        assertThat(result.withBillsDays()).isEqualTo(19L);
        assertThat(result.describe()).isEqualTo("At your usual £70.00 a week of everyday spending, £500.00 lasts about "
                + "7 weeks and 1 day, until Tue 2 Feb 2027. If bills come out of it too (£190.00 a week), it lasts about "
                + "2 weeks and 5 days.");
    }

    @Test
    void timeToSpendWithNoSpendingLoggedSaysSo() {
        TimeToSpend result = calculator.timeToSpend(inputs(List.of(), List.of(), List.of(), List.of()), money("100.00"));

        assertThat(result.everydayDays()).isNull();
        assertThat(result.describe()).startsWith("There is no spending logged yet");
    }

    private static OutlookInputs inputs(List<FinanceSnapshot.AccountRow> accounts, List<LedgerEntry> spends,
                                        List<FinanceSnapshot.RegularRow> regulars, List<FinanceSnapshot.GoalRow> goals) {
        return new OutlookInputs(TODAY, accounts, spends, regulars, goals, money("50.00"));
    }

    private static FinanceSnapshot.AccountRow account(String name, FinanceAccountKind kind, String balance) {
        return new FinanceSnapshot.AccountRow(name, name, kind, money(balance), RECENTLY);
    }

    private static LedgerEntry spend(int daysAgo, String amount, String category) {
        return new LedgerEntry(TODAY.minusDays(daysAgo), money(amount), category, SpendKind.of(category),
                LedgerEntry.Source.MONEY_PAGE, category);
    }

    /** One spend a day, today and the days before it. */
    private static List<LedgerEntry> daily(String amount, String category, int days) {
        List<LedgerEntry> spends = new ArrayList<>();
        for (int daysAgo = 0; daysAgo < days; daysAgo++) {
            spends.add(spend(daysAgo, amount, category));
        }
        return spends;
    }

    private static FinanceSnapshot.RegularRow regular(String name, String amount, Direction direction, LocalDate next) {
        return new FinanceSnapshot.RegularRow(name, name, money(amount), direction, Frequency.MONTH, next);
    }

    private static FinanceSnapshot.GoalRow goal(String name, String target, String saved, LocalDate due) {
        return new FinanceSnapshot.GoalRow(name, name, money(target), money(saved), due);
    }

    private static List<String> texts(Outlook outlook, Outlook.HeadsUpKind kind) {
        return outlook.headsUps().stream().filter(headsUp -> headsUp.kind() == kind).map(Outlook.HeadsUp::text).toList();
    }

    private static Money money(String amount) {
        return Money.parse(amount);
    }
}
