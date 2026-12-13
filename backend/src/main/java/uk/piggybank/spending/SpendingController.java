package uk.piggybank.spending;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uk.piggybank.account.Me;
import uk.piggybank.money.Amounts;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
public class SpendingController {

    public record WeekView(LocalDate weekStart, LocalDate weekEnd, String food, String transport, String other,
                           String total, String foodBudget, String foodLeft, int daysLeft, String foodPerDayLeft,
                           String summary) {
        static WeekView of(WeekSummary week) {
            return new WeekView(week.weekStart(), week.weekEnd(), Amounts.plain(week.food()), Amounts.plain(week.transport()),
                    Amounts.plain(week.other()), Amounts.plain(week.total()), Amounts.plain(week.foodBudget()),
                    Amounts.plain(week.foodLeft()), week.daysLeft(), Amounts.plain(week.foodPerDayLeft()), week.describe());
        }
    }

    public record ExpenseRequest(@NotNull ExpenseCategory category,
                                 @NotBlank @Size(max = 200) String description,
                                 @NotBlank String amount,
                                 LocalDate spentOn) {
    }

    public record ExpenseView(UUID id, ExpenseCategory category, String description, String amount, LocalDate spentOn) {
        static ExpenseView of(Expense expense) {
            return new ExpenseView(expense.getId(), expense.getCategory(), expense.getDescription(),
                    expense.getAmount().toPlainString(), expense.getSpentOn());
        }
    }

    private final SpendingService spending;
    private final Clock clock;

    public SpendingController(SpendingService spending, Clock clock) {
        this.spending = spending;
        this.clock = clock;
    }

    /** The week containing ?date=2026-12-12, or this week when no date is given. */
    @GetMapping("/api/spending/week")
    public WeekView week(@AuthenticationPrincipal Jwt token,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return WeekView.of(spending.week(Me.id(token), date != null ? date : LocalDate.now(clock)));
    }

    @PostMapping("/api/expenses")
    @ResponseStatus(HttpStatus.CREATED)
    public ExpenseView add(@AuthenticationPrincipal Jwt token, @Valid @RequestBody ExpenseRequest request) {
        return ExpenseView.of(spending.addExpense(Me.id(token), request.category(), request.description(),
                Amounts.notNegative("amount", request.amount()), request.spentOn()));
    }

    /** Expenses between two dates, newest first. Without dates: the last 30 days. */
    @GetMapping("/api/expenses")
    public List<ExpenseView> list(@AuthenticationPrincipal Jwt token,
                                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        LocalDate end = to != null ? to : LocalDate.now(clock);
        LocalDate start = from != null ? from : end.minusDays(30);
        return spending.expenses(Me.id(token), start, end).stream().map(ExpenseView::of).toList();
    }

    @DeleteMapping("/api/expenses/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt token, @PathVariable UUID id) {
        spending.deleteExpense(Me.id(token), id);
    }
}
