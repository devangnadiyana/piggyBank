package uk.piggybank.outlook;

import uk.piggybank.money.Money;

import java.time.LocalDate;

/**
 * How long an amount of money lasts at the usual pace.
 *
 * @param everydayDays  days it lasts on everyday spending alone; null with no spending logged
 * @param withBillsDays days it lasts if bills come out of it too; null with no spending or bills
 */
public record TimeToSpend(Money amount, Money everydayPerWeek, Money withBillsPerWeek, Long everydayDays,
                          Long withBillsDays, LocalDate today) {

    public String describe() {
        if (everydayDays == null) {
            return "There is no spending logged yet, so piggyBank cannot tell how long " + amount
                    + " would last. Log spending in the Spending table on your money page.";
        }
        String line = "At your usual " + everydayPerWeek + " a week of everyday spending, " + amount + " lasts about "
                + Days.length(everydayDays) + ", until " + Days.say(today.plusDays(everydayDays), today) + ".";
        if (withBillsDays != null && !withBillsPerWeek.equals(everydayPerWeek)) {
            line += " If bills come out of it too (" + withBillsPerWeek + " a week), it lasts about "
                    + Days.length(withBillsDays) + ".";
        }
        return line;
    }
}
