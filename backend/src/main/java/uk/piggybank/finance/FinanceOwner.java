package uk.piggybank.finance;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import uk.piggybank.account.Account;
import uk.piggybank.account.AccountRepository;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Whose money page is connected. In this version that is one person, named by email in the
 * settings (piggybank.finance.owner-email), because the Notion token in the settings can read
 * that person's money and must never be used for anyone else.
 */
@Component
public class FinanceOwner {

    private final String email;
    private final AccountRepository accounts;

    public FinanceOwner(@Value("${piggybank.finance.owner-email:}") String email, AccountRepository accounts) {
        this.email = email.strip().toLowerCase(Locale.ROOT);
        this.accounts = accounts;
    }

    /** The owner's account, once they have signed up. */
    public Optional<UUID> id() {
        return email.isEmpty() ? Optional.empty() : accounts.findByEmail(email).map(Account::getId);
    }

    public boolean is(UUID accountId) {
        return id().filter(accountId::equals).isPresent();
    }

    public void require(UUID accountId) {
        if (!is(accountId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "A money page can be connected for one person in this version of piggyBank, and it is not this account.");
        }
    }
}
