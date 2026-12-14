package uk.piggybank.finance.notion;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The four tables on the Notion money page, the columns piggyBank reads from each, and how to
 * create them. Table titles are matched loosely ("Pay & bills" works), and so are column names.
 */
public enum NotionMoneyTable {

    ACCOUNTS("Accounts", "balances", List.of("accounts", "balances")),
    SPENDING("Spending", "spends", List.of("spending", "spends", "spending log")),
    PAY_AND_BILLS("Pay and bills", "regular payments", List.of("pay and bills", "regular payments", "bills")),
    SAVINGS_GOALS("Savings goals", "goals", List.of("savings goals", "goals"));

    // Column names, as created by setUp() and read by NotionFinanceSource.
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

    /** The columns to create, as Notion property schemas. The title column comes first. */
    Map<String, Object> schema() {
        Map<String, Object> columns = new LinkedHashMap<>();
        columns.put("Name", Map.of("title", Map.of()));
        switch (this) {
            case ACCOUNTS -> {
                columns.put(TYPE, select("Current", "Savings", "Credit card", "Cash"));
                columns.put(BALANCE, pounds());
            }
            case SPENDING -> {
                columns.put(AMOUNT, pounds());
                columns.put(DATE, Map.of("date", Map.of()));
                columns.put(CATEGORY, select("Groceries", "Eating out", "Transport", "Shopping", "Fun", "Health", "Bills", "Other"));
            }
            case PAY_AND_BILLS -> {
                columns.put(AMOUNT, pounds());
                columns.put(IN_OR_OUT, select("In", "Out"));
                columns.put(EVERY, select("Week", "2 weeks", "4 weeks", "Month", "Year"));
                columns.put(NEXT_DATE, Map.of("date", Map.of()));
            }
            case SAVINGS_GOALS -> {
                columns.put(TARGET, pounds());
                columns.put(SAVED, pounds());
                columns.put(BY, Map.of("date", Map.of()));
            }
        }
        return columns;
    }

    private static Map<String, Object> pounds() {
        return Map.of("number", Map.of("format", "pound"));
    }

    private static Map<String, Object> select(String... options) {
        return Map.of("select", Map.of("options", Arrays.stream(options).map(name -> Map.of("name", name)).toList()));
    }
}
