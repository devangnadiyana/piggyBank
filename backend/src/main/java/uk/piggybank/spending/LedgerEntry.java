package uk.piggybank.spending;

import uk.piggybank.money.Money;

import java.time.LocalDate;

/**
 * One spend, counted once, whichever way it reached piggyBank.
 *
 * @param category the person's own label: "Eating out", "Groceries"...
 * @param source   where it came from: logged on the money page, a receipt photo, or typed into the app
 */
public record LedgerEntry(LocalDate on, Money amount, String category, SpendKind kind, Source source, String description) {

    public enum Source {
        MONEY_PAGE,
        RECEIPT,
        APP
    }
}
