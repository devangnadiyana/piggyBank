package uk.piggybank.spending;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import uk.piggybank.finance.LoggedSpend;
import uk.piggybank.finance.LoggedSpendRepository;
import uk.piggybank.receipt.Receipt;
import uk.piggybank.receipt.ReceiptRepository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * All of a person's spending in one list, each spend counted once.
 *
 * Spends logged on the money page always count. A receipt photo or a spend typed into the app
 * counts too, unless it matches a logged spend (see {@link SpendMatcher}): then it is the same
 * money, already counted.
 */
@Component
public class SpendingLedger {

    private final LoggedSpendRepository logged;
    private final ReceiptRepository receipts;
    private final ExpenseRepository expenses;

    public SpendingLedger(LoggedSpendRepository logged, ReceiptRepository receipts, ExpenseRepository expenses) {
        this.logged = logged;
        this.receipts = receipts;
        this.expenses = expenses;
    }

    /** Every spend from {@code from} to {@code to}, both included. */
    @Transactional(readOnly = true)
    public List<LedgerEntry> entries(UUID accountId, LocalDate from, LocalDate to) {
        // Logged spends a day either side are read too, so a receipt on the last day of the
        // period can still find its logged twin on the next day.
        List<LoggedSpend> loggedSpends = logged.findByAccountIdAndSpentOnBetween(accountId, from.minusDays(1), to.plusDays(1));
        List<Receipt> photos = receipts.findByAccountIdAndPurchasedOnBetweenOrderByPurchasedOnDesc(accountId, from, to);
        List<Expense> typedIn = expenses.findByAccountIdAndSpentOnBetweenOrderBySpentOnDesc(accountId, from, to);

        List<SpendMatcher.Spend> appSpends = new ArrayList<>();
        photos.forEach(receipt -> appSpends.add(new SpendMatcher.Spend("receipt:" + receipt.getId(), receipt.getPurchasedOn(), receipt.getTotal())));
        typedIn.forEach(expense -> appSpends.add(new SpendMatcher.Spend("app:" + expense.getId(), expense.getSpentOn(), expense.getAmount())));
        Set<String> alreadyLogged = SpendMatcher.alreadyLogged(appSpends, loggedSpends.stream()
                .map(spend -> new SpendMatcher.Spend(spend.getId().toString(), spend.getSpentOn(), spend.getAmount()))
                .toList());

        List<LedgerEntry> entries = new ArrayList<>();
        for (LoggedSpend spend : loggedSpends) {
            if (!spend.getSpentOn().isBefore(from) && !spend.getSpentOn().isAfter(to)) {
                entries.add(new LedgerEntry(spend.getSpentOn(), spend.getAmount(), spend.getCategory(),
                        SpendKind.of(spend.getCategory()), LedgerEntry.Source.MONEY_PAGE, spend.getDescription()));
            }
        }
        for (Receipt receipt : photos) {
            if (!alreadyLogged.contains("receipt:" + receipt.getId())) {
                entries.add(new LedgerEntry(receipt.getPurchasedOn(), receipt.getTotal(), "Groceries", SpendKind.FOOD,
                        LedgerEntry.Source.RECEIPT, receipt.getStore().displayName()));
            }
        }
        for (Expense expense : typedIn) {
            if (!alreadyLogged.contains("app:" + expense.getId())) {
                entries.add(new LedgerEntry(expense.getSpentOn(), expense.getAmount(), label(expense.getCategory()),
                        kind(expense.getCategory()), LedgerEntry.Source.APP, expense.getDescription()));
            }
        }
        return entries;
    }

    private static String label(ExpenseCategory category) {
        return switch (category) {
            case FOOD -> "Food";
            case TRANSPORT -> "Transport";
            case OTHER -> "Other";
        };
    }

    private static SpendKind kind(ExpenseCategory category) {
        return switch (category) {
            case FOOD -> SpendKind.FOOD;
            case TRANSPORT -> SpendKind.TRANSPORT;
            case OTHER -> SpendKind.OTHER;
        };
    }
}
