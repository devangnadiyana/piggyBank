package uk.piggybank.finance;

import java.util.Locale;

/**
 * What kind of account a balance belongs to. It decides how the balance counts:
 * current accounts and cash can be spent, savings are kept apart, and a credit card's balance is
 * money owed.
 */
public enum FinanceAccountKind {
    CURRENT,
    SAVINGS,
    CREDIT_CARD,
    CASH;

    /**
     * Reads what a person typed in Notion, forgivingly: "Credit card", "credit", "Savings account",
     * "ISA", "Cash". Anything unrecognised counts as a current account, the most common kind.
     */
    public static FinanceAccountKind parse(String text) {
        String words = text == null ? "" : text.strip().toLowerCase(Locale.ROOT);
        if (words.contains("credit")) {
            return CREDIT_CARD;
        }
        if (words.contains("saving") || words.contains("isa")) {
            return SAVINGS;
        }
        if (words.contains("cash")) {
            return CASH;
        }
        return CURRENT;
    }
}
