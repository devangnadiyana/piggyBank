package uk.piggybank.finance.notion;

import java.util.Arrays;
import java.util.List;

/**
 * The four tables on the Notion money page and the columns piggyBank reads from each. Table
 * titles are matched loosely ("Pay & bills" works), and so are column names.
 */
public enum NotionMoneyTable {

    ACCOUNTS("Accounts", "balances", List.of("accounts", "balances")),
    SPENDING("Spending", "spends", List.of("spending", "spends", "spending log")),
    PAY_AND_BILLS("Pay and bills", "regular payments", List.of("pay and bills", "regular payments", "bills")),
    SAVINGS_GOALS("Savings goals", "goals", List.of("savings goals", "goals"));

    // Column names, as read by NotionFinanceSource.
    static final String TYPE = "Type";
    static final String BALANCE = "Balance";
    static final String AMOUNT = "Amount";
    static final String DATE = "Date";
    static final String CATEGORY = "Category";
    static final String IN_OR_OUT = "In or out";
    static final String EVERY = "Every";
    static final String NEXT_DATE = "Next date";
    static final String TARGET = "Target";
    static final String SAVED = "Saved";
    static final String BY = "By";

    private final String title;
    private final String what;
    private final List<String> titles;

    NotionMoneyTable(String title, String what, List<String> titles) {
        this.title = title;
        this.what = what;
        this.titles = titles;
    }

    public String title() {
        return title;
    }

    /** What the table holds, for messages: "balances", "spends"... */
    public String what() {
        return what;
    }

    /** The table a Notion table title stands for, if any. */
    static NotionMoneyTable forTitle(String tableTitle) {
        String wanted = NotionValues.normalise(tableTitle);
        return Arrays.stream(values()).filter(table -> table.titles.contains(wanted)).findFirst().orElse(null);
    }
}
