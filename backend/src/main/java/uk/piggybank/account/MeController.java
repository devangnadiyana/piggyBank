package uk.piggybank.account;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import uk.piggybank.money.Amounts;

/**
 * The caller's own account. @AuthenticationPrincipal hands over the checked token, so a person
 * can only ever read or change their own settings.
 */
@RestController
@RequestMapping("/api/me")
public class MeController {

    /** "60.00" sets a weekly food budget; null or "" removes it. */
    public record BudgetRequest(String weeklyFoodBudget) {
    }

    public record BriefingRequest(boolean enabled) {
    }

    private final AccountService accounts;

    public MeController(AccountService accounts) {
        this.accounts = accounts;
    }

    @GetMapping
    public AccountView me(@AuthenticationPrincipal Jwt token) {
        return AccountView.of(accounts.require(Me.id(token)));
    }

    @PutMapping("/budget")
    public AccountView setBudget(@AuthenticationPrincipal Jwt token, @RequestBody BudgetRequest request) {
        String text = request.weeklyFoodBudget();
        var budget = text == null || text.isBlank() ? null : Amounts.notNegative("weeklyFoodBudget", text);
        return AccountView.of(accounts.setWeeklyFoodBudget(Me.id(token), budget));
    }

    @PutMapping("/briefing")
    public AccountView setBriefing(@AuthenticationPrincipal Jwt token, @RequestBody BriefingRequest request) {
        return AccountView.of(accounts.setBriefingEnabled(Me.id(token), request.enabled()));
    }
}
