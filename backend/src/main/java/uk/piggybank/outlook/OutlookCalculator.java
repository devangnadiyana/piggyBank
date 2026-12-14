package uk.piggybank.outlook;

import uk.piggybank.config.TimeConfig;
import uk.piggybank.finance.Direction;
import uk.piggybank.finance.FinanceAccountKind;
import uk.piggybank.finance.FinanceSnapshot;
import uk.piggybank.money.Money;
import uk.piggybank.spending.LedgerEntry;
import uk.piggybank.spending.SpendKind;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Works out the {@link Outlook} from a person's balances, spending, regular payments and goals.
 *
 * Plain Java with no database and no AI, so every rule can be unit tested with chosen dates and
 * amounts. The rules, in short:
 * <ul>
 *   <li>Money to spend is current accounts and cash, minus what is owed on cards. Savings are kept apart.</li>
 *   <li>The everyday rate is the average of the last 28 days (fewer if the log is newer). Bills are left
 *       out of it, because they are planned from the regular payments instead.</li>
 *   <li>Pay due today is taken to be in the balance already; a bill due today is taken to be still to
 *       come. Both choices err on the side of less money, never more.</li>
 *   <li>The projection takes away the everyday rate each day and adds or takes each regular payment
 *       on its date, for eight weeks.</li>
 * </ul>
 */
public class OutlookCalculator {

    static final int RECENT_DAYS = 28;
    static final int HORIZON_DAYS = 56;
    static final int NO_PAY_PERIOD_DAYS = 28;
    static final int NOT_UPDATED_AFTER_DAYS = 7;
    static final int CUTBACK_PERCENT = 25;
    static final Money WORTH_CUTTING_FROM = Money.parse("5.00");
    static final int RISING_PERCENT = 20;
    static final Money RISING_BY_AT_LEAST = Money.parse("5.00");
    static final Money SPARE_WORTH_MENTIONING = Money.parse("20.00");

    public Outlook calculate(OutlookInputs in) {
        return calculate(in, Adjustment.NONE);
    }

    public Outlook calculate(OutlookInputs in, Adjustment change) {
        LocalDate today = in.today();

        // 1. Balances.
        Money cash = Money.ZERO;
        Money owed = Money.ZERO;
        Money savings = Money.ZERO;
        List<String> notUpdated = new ArrayList<>();
        for (FinanceSnapshot.AccountRow account : in.accounts()) {
            switch (account.kind()) {
                case CURRENT, CASH -> cash = cash.plus(account.balance());
                case CREDIT_CARD -> owed = owed.plus(account.balance());
                case SAVINGS -> savings = savings.plus(account.balance());
            }
            if (LocalDate.ofInstant(account.updatedAt(), TimeConfig.UK).isBefore(today.minusDays(NOT_UPDATED_AFTER_DAYS))) {
                notUpdated.add(account.name());
            }
        }
        boolean balancesKnown = !in.accounts().isEmpty();
        Money spendable = cash.minus(owed).minus(change.oneOff());
        Outlook.Balances balances = new Outlook.Balances(balancesKnown, spendable, savings, owed, notUpdated);

        // 2. Everyday spending: the last 28 days, and the 28 before them to compare.
        List<LedgerEntry> everyday = in.spends().stream()
                .filter(spend -> spend.kind() != SpendKind.BILLS && !spend.on().isAfter(today))
                .toList();
        LocalDate earliest = everyday.stream().map(LedgerEntry::on).min(Comparator.naturalOrder()).orElse(null);
        boolean spendingKnown = earliest != null;
        LocalDate recentFrom = spendingKnown ? later(today.minusDays(RECENT_DAYS - 1), earliest) : today;
        Rates recent = Rates.of(everyday, recentFrom, today, change);
        LocalDate previousTo = today.minusDays(RECENT_DAYS);
        Rates previous = null;
        if (spendingKnown && !earliest.isAfter(previousTo)) {
            previous = Rates.of(everyday, later(previousTo.minusDays(RECENT_DAYS - 1), earliest), previousTo, Adjustment.NONE);
        }
        BigDecimal perDay = recent.perDay();
        Money perWeek = recent.perWeek();
        List<Outlook.CategoryTrend> categories = new ArrayList<>();
        for (String key : recent.totals().keySet()) {
            Money now = recent.perWeek(key);
            Money before = previous == null ? null : previous.perWeek(key);
            Integer changePercent = before == null || before.isZero() ? null
                    : BigDecimal.valueOf(now.minus(before).pence() * 100L)
                            .divide(BigDecimal.valueOf(before.pence()), 0, RoundingMode.HALF_EVEN).intValueExact();
            categories.add(new Outlook.CategoryTrend(recent.labels().get(key), now, before, changePercent));
        }
        categories.sort(Comparator.comparing(Outlook.CategoryTrend::perWeek).reversed());
        Outlook.Spending spending = new Outlook.Spending(spendingKnown, spendingKnown ? recent.days() : 0, perWeek,
                previous == null ? null : previous.perWeek(), categories);

        // 3. Every regular payment in the next eight weeks.
        LocalDate horizonEnd = today.plusDays(HORIZON_DAYS);
        List<Outlook.Payment> payments = new ArrayList<>();
        for (FinanceSnapshot.RegularRow regular : in.regulars()) {
            LocalDate from = regular.direction() == Direction.IN ? today.plusDays(1) : today;
            for (LocalDate on : regular.every().datesBetween(regular.nextOn(), from, horizonEnd)) {
                payments.add(new Outlook.Payment(regular.name(), regular.amount(), regular.direction(), on, null));
            }
        }
        payments.sort(Comparator.comparing(Outlook.Payment::on).thenComparing(Outlook.Payment::name));

        // 4. This week, Monday to Sunday.
        LocalDate weekFrom = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate weekTo = weekFrom.plusDays(6);
        Money spentThisWeek = Money.sum(everyday.stream().filter(spend -> !spend.on().isBefore(weekFrom)).map(LedgerEntry::amount).toList());
        Money expectedThisWeek = spentThisWeek.plus(forDays(perDay, ChronoUnit.DAYS.between(today, weekTo)));
        Outlook.ThisWeek thisWeek = new Outlook.ThisWeek(weekFrom, weekTo, spentThisWeek, expectedThisWeek,
                billsBetween(payments, today, weekTo));

        // 5. Safe to spend until the day before the next pay.
        LocalDate payday = payments.stream().filter(payment -> payment.direction() == Direction.IN)
                .map(Outlook.Payment::on).findFirst().orElse(null);
        LocalDate lastDay = payday != null ? payday.minusDays(1) : today.plusDays(NO_PAY_PERIOD_DAYS - 1);
        int days = (int) ChronoUnit.DAYS.between(today, lastDay) + 1;
        Money billsBefore = billsBetween(payments, today, lastDay);
        Money safe = spendable.minus(billsBefore).minus(in.buffer());
        Money usual = forDays(perDay, days);
        Outlook.UntilPay untilPay = new Outlook.UntilPay(payday, lastDay, days, billsBefore, in.buffer(), safe,
                safe.isPositive() ? safe.dividedBy(days) : Money.ZERO, usual, safe.minus(usual));

        // 6. The balance day by day for eight weeks.
        Map<LocalDate, Long> regularByDay = new HashMap<>();
        for (Outlook.Payment payment : payments) {
            long pence = payment.direction() == Direction.IN ? payment.amount().pence() : -payment.amount().pence();
            regularByDay.merge(payment.on(), pence, Long::sum);
        }
        long regularSoFar = regularByDay.getOrDefault(today, 0L);
        Money balance = spendable.plus(Money.ofPence(regularSoFar));
        Money lowest = balance;
        LocalDate lowestOn = today;
        LocalDate runsOutOn = balance.isNegative() ? today : null;
        Money lowestBeforePay = balance;
        LocalDate lowestBeforePayOn = today;
        for (int day = 1; day <= HORIZON_DAYS; day++) {
            LocalDate date = today.plusDays(day);
            regularSoFar += regularByDay.getOrDefault(date, 0L);
            balance = spendable.minus(forDays(perDay, day)).plus(Money.ofPence(regularSoFar));
            if (balance.isLessThan(lowest)) {
                lowest = balance;
                lowestOn = date;
            }
            if (runsOutOn == null && balance.isNegative()) {
                runsOutOn = date;
            }
            if (payday != null && date.isBefore(payday) && balance.isLessThan(lowestBeforePay)) {
                lowestBeforePay = balance;
                lowestBeforePayOn = date;
            }
        }
        Outlook.Projection projection = new Outlook.Projection(HORIZON_DAYS, lowest, lowestOn, runsOutOn, balance, horizonEnd);

        // 7. An average week, with regular payments spread evenly.
        Money income = Money.ZERO;
        Money bills = Money.ZERO;
        for (FinanceSnapshot.RegularRow regular : in.regulars()) {
            Money weekly = regular.every().perWeek(regular.amount());
            if (regular.direction() == Direction.IN) {
                income = income.plus(weekly);
            } else {
                bills = bills.plus(weekly);
            }
        }
        Money net = income.minus(bills).minus(perWeek);
        Outlook.Weekly weekly = new Outlook.Weekly(income, bills, perWeek, net);

        // 8. What is coming up, and the regular costs, biggest first.
        List<Outlook.Payment> comingUp = payments.stream()
                .filter(payment -> payment.on().isBefore(today.plusDays(RECENT_DAYS)))
                .toList();
        List<Outlook.Payment> regularCosts = in.regulars().stream()
                .filter(regular -> regular.direction() == Direction.OUT)
                .sorted(Comparator.comparing((FinanceSnapshot.RegularRow regular) -> regular.every().perWeek(regular.amount())).reversed())
                .map(regular -> new Outlook.Payment(regular.name(), regular.amount(), Direction.OUT,
                        regular.every().datesBetween(regular.nextOn(), today, today.plusYears(1)).stream().findFirst().orElse(regular.nextOn()),
                        regular.every().describe()))
                .toList();

        // 9. Goals, 10. where cutting back helps most, 11. heads-ups.
        List<Outlook.GoalProgress> goals = in.goals().stream().map(goal -> progress(goal, net, today)).toList();
        List<Outlook.Cutback> cutbacks = categories.stream()
                .filter(trend -> !trend.perWeek().isLessThan(WORTH_CUTTING_FROM))
                .limit(3)
                .map(trend -> {
                    Money saving = trend.perWeek().times(BigDecimal.valueOf(CUTBACK_PERCENT, 2));
                    return new Outlook.Cutback(trend.category(), trend.perWeek(), CUTBACK_PERCENT, saving, saving.times(52));
                })
                .toList();

        List<Outlook.HeadsUp> headsUps = new ArrayList<>();
        String untilPayday = payday != null ? "pay on " + Days.say(payday, today) : Days.say(lastDay, today);
        if (!balancesKnown) {
            headsUps.add(new Outlook.HeadsUp(Outlook.HeadsUpKind.NO_BALANCES,
                    "Add your account balances to the Accounts table on your money page to see how long your money lasts."));
        }
        if (!spendingKnown) {
            headsUps.add(new Outlook.HeadsUp(Outlook.HeadsUpKind.NO_SPENDING,
                    "Log your spending in the Spending table on your money page to see your weekly rate and where to cut back."));
        }
        if (balancesKnown) {
            if (runsOutOn != null) {
                String beforePay = payday != null && runsOutOn.isBefore(payday) ? " That is before " + untilPayday + "." : "";
                headsUps.add(new Outlook.HeadsUp(Outlook.HeadsUpKind.RUNS_OUT, "At this pace your money runs out around "
                        + Days.say(runsOutOn, today) + ", in " + Days.length(ChronoUnit.DAYS.between(today, runsOutOn)) + "." + beforePay));
            } else if (payday != null && lowestBeforePay.isLessThan(in.buffer())) {
                headsUps.add(new Outlook.HeadsUp(Outlook.HeadsUpKind.LOW_BEFORE_PAY, "Your balance gets down to " + lowestBeforePay
                        + " on " + Days.say(lowestBeforePayOn, today) + ", before " + untilPayday + "."));
            }
            if (spendingKnown && untilPay.spare().isNegative()) {
                headsUps.add(new Outlook.HeadsUp(Outlook.HeadsUpKind.OVER_PACE, safe.isPositive()
                        ? "At your usual pace you would spend " + usual + " before " + untilPayday + ", but only " + safe
                        + " is safe to spend. Aim for about " + untilPay.safePerDay() + " a day."
                        : "Bills before " + untilPayday + " use up everything above your " + in.buffer()
                        + " cushion. Keep spending to essentials until then."));
            }
        }
        goals.stream().filter(goal -> goal.status() == Outlook.GoalStatus.BEHIND).findFirst().ifPresent(goal ->
                headsUps.add(new Outlook.HeadsUp(Outlook.HeadsUpKind.GOAL_BEHIND, "'" + goal.name() + "' needs "
                        + goal.neededPerWeek() + " a week to reach " + goal.target() + " by " + Days.say(goal.dueOn(), today)
                        + (net.isPositive() ? ", and about " + net + " is left over each week." : ", and nothing is left over each week at the moment."))));
        categories.stream()
                .filter(trend -> trend.changePercent() != null && trend.changePercent() >= RISING_PERCENT
                        && !trend.perWeek().minus(trend.previousPerWeek()).isLessThan(RISING_BY_AT_LEAST))
                .findFirst()
                .ifPresent(trend -> headsUps.add(new Outlook.HeadsUp(Outlook.HeadsUpKind.RISING, trend.category() + " is up "
                        + trend.changePercent() + "% on the four weeks before: " + trend.perWeek() + " a week, was "
                        + trend.previousPerWeek() + ".")));
        if (!notUpdated.isEmpty()) {
            headsUps.add(new Outlook.HeadsUp(Outlook.HeadsUpKind.NOT_UPDATED, "The balance of '" + notUpdated.getFirst()
                    + "' has not been updated for over a week. Update it on your money page so the numbers stay right."));
        }
        if (balancesKnown && spendingKnown && !untilPay.spare().isLessThan(SPARE_WORTH_MENTIONING)) {
            Outlook.GoalProgress towards = goals.stream()
                    .filter(goal -> goal.status() != Outlook.GoalStatus.REACHED)
                    .min(Comparator.comparing(goal -> goal.status() == Outlook.GoalStatus.BEHIND ? 0 : 1))
                    .orElse(null);
            headsUps.add(new Outlook.HeadsUp(Outlook.HeadsUpKind.SPARE, "You have about " + untilPay.spare()
                    + " to spare before " + untilPayday + "." + (towards == null ? ""
                    : " Putting some towards '" + towards.name() + "' would "
                    + (towards.status() == Outlook.GoalStatus.BEHIND ? "help it catch up." : "get you there sooner."))));
        }

        return new Outlook(today, balances, spending, thisWeek, untilPay, projection, weekly, comingUp, regularCosts,
                goals, cutbacks, headsUps);
    }

    /** How long an amount lasts at the usual pace, with and without bills. */
    public TimeToSpend timeToSpend(OutlookInputs in, Money amount) {
        Outlook outlook = calculate(in);
        Money everyday = outlook.spending().perWeek();
        Money withBills = everyday.plus(outlook.weekly().bills());
        return new TimeToSpend(amount, everyday, withBills, daysToSpend(amount, everyday), daysToSpend(amount, withBills), in.today());
    }

    /**
     * The outlook as it is, and as it would be after the change.
     *
     * @throws IllegalArgumentException when the category to cut has no recent spending, naming the
     *                                  categories that do, so the change is never silently ignored
     */
    public WhatIf whatIf(OutlookInputs in, Adjustment change) {
        Outlook before = calculate(in);
        if (change.category() != null) {
            List<String> categories = before.spending().categories().stream().map(Outlook.CategoryTrend::category).toList();
            boolean found = categories.stream().anyMatch(category -> category.equalsIgnoreCase(change.category().strip()));
            if (!found) {
                throw new IllegalArgumentException("There is no spending in '" + change.category().strip()
                        + "' in the last four weeks." + (categories.isEmpty() ? ""
                        : " Categories with spending: " + String.join(", ", categories) + "."));
            }
        }
        return new WhatIf(change.describe(), before, calculate(in, change));
    }

    private static Long daysToSpend(Money amount, Money perWeek) {
        return perWeek.isPositive() ? Math.ceilDiv(amount.pence() * 7, perWeek.pence()) : null;
    }

    private static Outlook.GoalProgress progress(FinanceSnapshot.GoalRow goal, Money netPerWeek, LocalDate today) {
        Money remaining = Money.max(Money.ZERO, goal.target().minus(goal.saved()));
        if (remaining.isZero()) {
            return new Outlook.GoalProgress(goal.name(), goal.target(), goal.saved(), Money.ZERO, goal.dueOn(), null, null,
                    Outlook.GoalStatus.REACHED);
        }
        LocalDate reachedAround = netPerWeek.isPositive()
                ? today.plusDays(Math.ceilDiv(remaining.pence() * 7, netPerWeek.pence()))
                : null;
        Money needed = null;
        if (goal.dueOn() != null) {
            long daysLeft = ChronoUnit.DAYS.between(today, goal.dueOn());
            long weeksLeft = Math.max(1, Math.ceilDiv(daysLeft, 7));
            // Rounded up: "needs £16.47 a week" must be enough, not a penny short.
            needed = daysLeft <= 0 ? remaining : Money.ofPence(Math.ceilDiv(remaining.pence(), weeksLeft));
        }
        Outlook.GoalStatus status;
        if (needed != null) {
            status = netPerWeek.isLessThan(needed) ? Outlook.GoalStatus.BEHIND : Outlook.GoalStatus.ON_TRACK;
        } else {
            status = netPerWeek.isPositive() ? Outlook.GoalStatus.ON_TRACK : Outlook.GoalStatus.NOT_SAVING;
        }
        return new Outlook.GoalProgress(goal.name(), goal.target(), goal.saved(), remaining, goal.dueOn(), needed,
                reachedAround, status);
    }

    private static Money billsBetween(List<Outlook.Payment> payments, LocalDate from, LocalDate to) {
        return Money.sum(payments.stream()
                .filter(payment -> payment.direction() == Direction.OUT && !payment.on().isBefore(from) && !payment.on().isAfter(to))
                .map(Outlook.Payment::amount)
                .toList());
    }

    /** The daily rate (in pence, unrounded) over a number of days, rounded once to the penny. */
    private static Money forDays(BigDecimal penceADay, long days) {
        return Money.ofPence(penceADay.multiply(BigDecimal.valueOf(days)).setScale(0, RoundingMode.HALF_EVEN).longValueExact());
    }

    private static LocalDate later(LocalDate a, LocalDate b) {
        return a.isAfter(b) ? a : b;
    }

    /**
     * Spending totals over a period, by category. Categories are grouped ignoring capitals, and
     * shown with the label first seen.
     */
    private record Rates(int days, Map<String, Money> totals, Map<String, String> labels, Money total) {

        static Rates of(List<LedgerEntry> spends, LocalDate from, LocalDate to, Adjustment change) {
            Map<String, Money> totals = new LinkedHashMap<>();
            Map<String, String> labels = new HashMap<>();
            for (LedgerEntry spend : spends) {
                if (!spend.on().isBefore(from) && !spend.on().isAfter(to)) {
                    String key = key(spend.category());
                    totals.merge(key, spend.amount(), Money::plus);
                    labels.putIfAbsent(key, spend.category().strip());
                }
            }
            if (change.category() != null && totals.containsKey(key(change.category()))) {
                String key = key(change.category());
                Money kept = totals.get(key).times(BigDecimal.valueOf(100 - change.cutPercent(), 2));
                totals.put(key, kept);
            }
            return new Rates((int) ChronoUnit.DAYS.between(from, to) + 1, totals, labels, Money.sum(totals.values()));
        }

        BigDecimal perDay() {
            return BigDecimal.valueOf(total.pence()).divide(BigDecimal.valueOf(days), 6, RoundingMode.HALF_EVEN);
        }

        Money perWeek() {
            return forDays(perDay(), 7);
        }

        Money perWeek(String key) {
            Money categoryTotal = totals.getOrDefault(key, Money.ZERO);
            return forDays(BigDecimal.valueOf(categoryTotal.pence()).divide(BigDecimal.valueOf(days), 6, RoundingMode.HALF_EVEN), 7);
        }

        private static String key(String category) {
            return category.strip().toLowerCase(Locale.ROOT);
        }
    }
}
