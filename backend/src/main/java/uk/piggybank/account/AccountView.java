package uk.piggybank.account;

import uk.piggybank.money.Amounts;

import java.util.UUID;

/**
 * What the API shows of an account. A separate record, so the password hash can never leak into
 * a response by accident.
 */
public record AccountView(UUID id, String email, String displayName, String weeklyFoodBudget, boolean briefingEnabled) {

    public static AccountView of(Account account) {
        return new AccountView(account.getId(), account.getEmail(), account.getDisplayName(),
                Amounts.plain(account.getWeeklyFoodBudget()), account.isBriefingEnabled());
    }
}
