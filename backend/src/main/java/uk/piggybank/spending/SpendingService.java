package uk.piggybank.spending;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import uk.piggybank.account.AccountService;
import uk.piggybank.money.Money;
import uk.piggybank.receipt.Receipt;
import uk.piggybank.receipt.ReceiptRepository;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.UUID;

/**
 * Where the money went this week, and how much is left of the food budget.
 */
@Service
public class SpendingService {

    private final ReceiptRepository receipts;
    private final ExpenseRepository expenses;
    private final AccountService accounts;
    private final Clock clock;

    public SpendingService(ReceiptRepository receipts, ExpenseRepository expenses, AccountService accounts, Clock clock) {
        this.receipts = receipts;
        this.expenses = expenses;
        this.accounts = accounts;
        this.clock = clock;
    }

    /** The Monday-to-Sunday week containing the given date. */
    @Transactional(readOnly = true)
    public WeekSummary week(UUID accountId, LocalDate anyDayInWeek) {
        LocalDate start = anyDayInWeek.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate end = start.plusDays(6);

        Money fromReceipts = Money.sum(receipts.findByAccountIdAndPurchasedOnBetweenOrderByPurchasedOnDesc(accountId, start, end)
                .stream().map(Receipt::getTotal).toList());
        List<Expense> typedIn = expenses.findByAccountIdAndSpentOnBetweenOrderBySpentOnDesc(accountId, start, end);
        Money food = fromReceipts.plus(total(typedIn, ExpenseCategory.FOOD));
        Money transport = total(typedIn, ExpenseCategory.TRANSPORT);
        Money other = total(typedIn, ExpenseCategory.OTHER);

        LocalDate today = LocalDate.now(clock);
        int daysLeft;
        if (today.isBefore(start)) {
            daysLeft = 7;
        } else if (today.isAfter(end)) {
            daysLeft = 0;
        } else {
            daysLeft = (int) ChronoUnit.DAYS.between(today, end) + 1;   // today counts
        }

        Money budget = accounts.require(accountId).getWeeklyFoodBudget();
        Money left = budget == null ? null : budget.minus(food);
        Money perDay = left != null && left.isPositive() && daysLeft > 0 ? left.dividedBy(daysLeft) : null;

        return new WeekSummary(start, end, food, transport, other, food.plus(transport).plus(other),
                budget, left, daysLeft, perDay);
    }

    @Transactional
    public Expense addExpense(UUID accountId, ExpenseCategory category, String description, Money amount, LocalDate spentOn) {
        return expenses.save(new Expense(accountId, category, description.strip(), amount,
                spentOn != null ? spentOn : LocalDate.now(clock), clock.instant()));
    }

    @Transactional(readOnly = true)
    public List<Expense> expenses(UUID accountId, LocalDate from, LocalDate to) {
        return expenses.findByAccountIdAndSpentOnBetweenOrderBySpentOnDesc(accountId, from, to);
    }

    @Transactional
    public void deleteExpense(UUID accountId, UUID expenseId) {
        Expense expense = expenses.findByIdAndAccountId(expenseId, accountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No such expense."));
        expenses.delete(expense);
    }

    private static Money total(List<Expense> expenses, ExpenseCategory category) {
        return Money.sum(expenses.stream()
                .filter(expense -> expense.getCategory() == category)
                .map(Expense::getAmount)
                .toList());
    }
}
