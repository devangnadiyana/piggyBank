package uk.piggybank.finance.notion;

import uk.piggybank.finance.Direction;
import uk.piggybank.finance.FinanceAccountKind;
import uk.piggybank.finance.FinanceSnapshot;
import uk.piggybank.finance.FinanceSource;
import uk.piggybank.finance.Frequency;
import uk.piggybank.money.Money;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static uk.piggybank.finance.notion.NotionMoneyTable.AMOUNT;
import static uk.piggybank.finance.notion.NotionMoneyTable.BALANCE;
import static uk.piggybank.finance.notion.NotionMoneyTable.BY;
import static uk.piggybank.finance.notion.NotionMoneyTable.CATEGORY;
import static uk.piggybank.finance.notion.NotionMoneyTable.DATE;
import static uk.piggybank.finance.notion.NotionMoneyTable.EVERY;
import static uk.piggybank.finance.notion.NotionMoneyTable.IN_OR_OUT;
import static uk.piggybank.finance.notion.NotionMoneyTable.NEXT_DATE;
import static uk.piggybank.finance.notion.NotionMoneyTable.SAVED;
import static uk.piggybank.finance.notion.NotionMoneyTable.TARGET;
import static uk.piggybank.finance.notion.NotionMoneyTable.TYPE;
import static uk.piggybank.finance.notion.NotionValues.column;
import static uk.piggybank.finance.notion.NotionValues.date;
import static uk.piggybank.finance.notion.NotionValues.number;
import static uk.piggybank.finance.notion.NotionValues.text;
import static uk.piggybank.finance.notion.NotionValues.title;

/**
 * Reads a person's money from their Notion money page: the four tables on it (Accounts,
 * Spending, Pay and bills, Savings goals).
 *
 * A row that cannot be used (no amount, say) is left out and named in the snapshot's problems,
 * so one typo never stops the rest from being read. A missing table just means that part is empty.
 */
public class NotionFinanceSource implements FinanceSource {

    private final NotionClient notion;
    private final String pageId;
    private final Clock clock;

    public NotionFinanceSource(NotionClient notion, String pageId, Clock clock) {
        this.notion = notion;
        this.pageId = pageId;
        this.clock = clock;
    }

    @Override
    public String name() {
        return "Notion";
    }

    @Override
    public FinanceSnapshot read() {
        Map<NotionMoneyTable, String> tables = findTables();
        List<String> problems = new ArrayList<>();
        for (NotionMoneyTable table : NotionMoneyTable.values()) {
            if (!tables.containsKey(table)) {
                problems.add("There is no '" + table.title() + "' table on the money page, so piggyBank has no " + table.what() + ".");
            }
        }

        List<FinanceSnapshot.AccountRow> accounts = new ArrayList<>();
        for (Map<String, Object> row : rowsOf(tables, NotionMoneyTable.ACCOUNTS)) {
            account(row, problems, accounts);
        }
        List<FinanceSnapshot.SpendRow> spends = new ArrayList<>();
        for (Map<String, Object> row : rowsOf(tables, NotionMoneyTable.SPENDING)) {
            spend(row, problems, spends);
        }
        List<FinanceSnapshot.RegularRow> regulars = new ArrayList<>();
        for (Map<String, Object> row : rowsOf(tables, NotionMoneyTable.PAY_AND_BILLS)) {
            regular(row, problems, regulars);
        }
        List<FinanceSnapshot.GoalRow> goals = new ArrayList<>();
        for (Map<String, Object> row : rowsOf(tables, NotionMoneyTable.SAVINGS_GOALS)) {
            goal(row, problems, goals);
        }
        return new FinanceSnapshot(accounts, spends, regulars, goals, problems);
    }

    /** Creates whichever of the four tables the page does not have yet. Existing tables are left alone. */
    @Override
    public List<String> setUp() {
        Map<NotionMoneyTable, String> tables = findTables();
        List<String> created = new ArrayList<>();
        for (NotionMoneyTable table : NotionMoneyTable.values()) {
            if (!tables.containsKey(table)) {
                notion.createDatabase(pageId, table.title(), table.schema());
                created.add(table.title());
            }
        }
        return created;
    }

    private Map<NotionMoneyTable, String> findTables() {
        Map<NotionMoneyTable, String> tables = new EnumMap<>(NotionMoneyTable.class);
        for (NotionClient.ChildDatabase database : notion.childDatabases(pageId)) {
            NotionMoneyTable table = NotionMoneyTable.forTitle(database.title());
            if (table != null) {
                tables.putIfAbsent(table, database.id());
            }
        }
        return tables;
    }

    private List<Map<String, Object>> rowsOf(Map<NotionMoneyTable, String> tables, NotionMoneyTable table) {
        String databaseId = tables.get(table);
        return databaseId == null ? List.of() : notion.rows(notion.dataSourceId(databaseId));
    }

    private static void account(Map<String, Object> row, List<String> problems, List<FinanceSnapshot.AccountRow> accounts) {
        String name = nameOr(row, "An account");
        BigDecimal balance = number(column(row, BALANCE));
        if (balance == null) {
            problems.add("Accounts: '" + name + "' has no balance, so it was left out.");
            return;
        }
        FinanceAccountKind kind = FinanceAccountKind.parse(text(column(row, TYPE)));
        // A card balance is what is owed, whichever way round it was typed.
        Money amount = Money.ofPounds(kind == FinanceAccountKind.CREDIT_CARD ? balance.abs() : balance);
        accounts.add(new FinanceSnapshot.AccountRow(id(row), name, kind, amount, NotionValues.lastEdited(row)));
    }

    private void spend(Map<String, Object> row, List<String> problems, List<FinanceSnapshot.SpendRow> spends) {
        String category = text(column(row, CATEGORY));
        String name = nameOr(row, category.isEmpty() ? "A spend" : category);
        BigDecimal amount = number(column(row, AMOUNT));
        if (amount == null) {
            problems.add("Spending: '" + name + "' has no amount, so it was left out.");
            return;
        }
        // A spend logged without a date counts on the day it was added to Notion.
        LocalDate day = date(column(row, DATE));
        if (day == null) {
            day = NotionValues.createdOn(row);
        }
        if (day == null) {
            day = LocalDate.now(clock);
        }
        spends.add(new FinanceSnapshot.SpendRow(id(row), name, Money.ofPounds(amount), day,
                category.isEmpty() ? "Other" : category));
    }

    private static void regular(Map<String, Object> row, List<String> problems, List<FinanceSnapshot.RegularRow> regulars) {
        String name = nameOr(row, "A payment");
        BigDecimal amount = number(column(row, AMOUNT));
        Frequency every = Frequency.parse(text(column(row, EVERY)));
        LocalDate next = date(column(row, NEXT_DATE));
        if (amount == null) {
            problems.add("Pay and bills: '" + name + "' has no amount, so it was left out.");
        } else if (every == null) {
            problems.add("Pay and bills: '" + name + "' needs Every (Week, 2 weeks, 4 weeks, Month or Year), so it was left out.");
        } else if (next == null) {
            problems.add("Pay and bills: '" + name + "' needs a Next date, so it was left out.");
        } else {
            regulars.add(new FinanceSnapshot.RegularRow(id(row), name, Money.ofPounds(amount.abs()),
                    Direction.parse(text(column(row, IN_OR_OUT))), every, next));
        }
    }

    private static void goal(Map<String, Object> row, List<String> problems, List<FinanceSnapshot.GoalRow> goals) {
        String name = nameOr(row, "A goal");
        BigDecimal target = number(column(row, TARGET));
        if (target == null || target.signum() <= 0) {
            problems.add("Savings goals: '" + name + "' needs a Target above £0, so it was left out.");
            return;
        }
        BigDecimal saved = number(column(row, SAVED));
        goals.add(new FinanceSnapshot.GoalRow(id(row), name, Money.ofPounds(target),
                saved == null ? Money.ZERO : Money.ofPounds(saved), date(column(row, BY))));
    }

    private static String nameOr(Map<String, Object> row, String fallback) {
        String name = title(row);
        return name.isEmpty() ? fallback : name;
    }

    private static String id(Map<String, Object> row) {
        return String.valueOf(row.get("id"));
    }
}
