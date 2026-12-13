package uk.piggybank.account;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import uk.piggybank.money.Money;

import java.time.Clock;
import java.util.Locale;
import java.util.UUID;

/**
 * Signing up, logging in and changing your own settings.
 */
@Service
public class AccountService {

    private final AccountRepository accounts;
    private final PasswordEncoder passwords;
    private final Clock clock;

    public AccountService(AccountRepository accounts, PasswordEncoder passwords, Clock clock) {
        this.accounts = accounts;
        this.passwords = passwords;
        this.clock = clock;
    }

    @Transactional
    public Account register(String email, String password, String displayName) {
        String address = normalise(email);
        if (accounts.existsByEmail(address)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with that email already exists.");
        }
        Account account = new Account(address, passwords.encode(password), displayName.strip(), clock.instant());
        try {
            // saveAndFlush writes now, inside this method, so a duplicate email that slipped past
            // the check above (two sign-ups in the same instant) is caught here as a 409.
            return accounts.saveAndFlush(account);
        } catch (DataIntegrityViolationException sameEmailAtTheSameTime) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with that email already exists.");
        }
    }

    /**
     * The same answer for "no such email" and "wrong password", so a stranger cannot use the
     * login form to find out who has an account.
     */
    @Transactional(readOnly = true)
    public Account login(String email, String password) {
        Account account = accounts.findByEmail(normalise(email)).orElse(null);
        if (account == null || !passwords.matches(password, account.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Wrong email or password.");
        }
        return account;
    }

    /** The account a login token belongs to. A token for a deleted account is no longer valid. */
    @Transactional(readOnly = true)
    public Account require(UUID accountId) {
        return accounts.findById(accountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "This account no longer exists."));
    }

    @Transactional
    public Account setWeeklyFoodBudget(UUID accountId, Money budget) {
        Account account = require(accountId);
        account.setWeeklyFoodBudget(budget);
        return account;   // inside a transaction, a changed entity is saved automatically at the end
    }

    @Transactional
    public Account setBriefingEnabled(UUID accountId, boolean enabled) {
        Account account = require(accountId);
        account.setBriefingEnabled(enabled);
        return account;
    }

    private static String normalise(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
