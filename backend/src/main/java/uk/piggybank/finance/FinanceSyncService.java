package uk.piggybank.finance;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Copies a person's money page into piggyBank's database.
 *
 * Each sync replaces the whole copy: the page is small (hundreds of rows, not millions), and a
 * full copy means a row deleted or edited in Notion is deleted or edited here too, with no
 * bookkeeping. Reading Notion happens outside the database transaction, because a slow network
 * call should never hold the database. If the read fails, the last good copy stays, so the
 * outlook keeps working, and the reason is kept to show in the app.
 */
@Service
public class FinanceSyncService {

    private static final Logger log = LoggerFactory.getLogger(FinanceSyncService.class);

    /** What a sync read, for the app to show. */
    public record SyncResult(String source, Instant syncedAt, int accounts, int spends, int regularPayments, int goals,
                             List<String> problems) {
    }

    private final FinanceSource source;
    private final FinanceAccountRepository accounts;
    private final LoggedSpendRepository spends;
    private final RegularPaymentRepository regulars;
    private final SavingsGoalRepository goals;
    private final FinanceSyncRepository syncs;
    private final TransactionTemplate transaction;
    private final Clock clock;

    public FinanceSyncService(FinanceSource source, FinanceAccountRepository accounts, LoggedSpendRepository spends,
                              RegularPaymentRepository regulars, SavingsGoalRepository goals, FinanceSyncRepository syncs,
                              TransactionTemplate transaction, Clock clock) {
        this.source = source;
        this.accounts = accounts;
        this.spends = spends;
        this.regulars = regulars;
        this.goals = goals;
        this.syncs = syncs;
        this.transaction = transaction;
        this.clock = clock;
    }

    public SyncResult sync(UUID accountId) {
        FinanceSnapshot snapshot;
        try {
            snapshot = source.read();
        } catch (FinanceSourceException failed) {
            transaction.executeWithoutResult(status -> {
                FinanceSync sync = syncs.findById(accountId).orElseGet(() -> new FinanceSync(accountId, source.name()));
                sync.failed(source.name(), failed.getMessage());
                syncs.save(sync);
            });
            log.warn("Could not read the money page from {}: {}", source.name(), failed.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, failed.getMessage());
        }

        Instant now = clock.instant();
        transaction.executeWithoutResult(status -> {
            accounts.deleteAllFor(accountId);
            spends.deleteAllFor(accountId);
            regulars.deleteAllFor(accountId);
            goals.deleteAllFor(accountId);
            accounts.saveAll(snapshot.accounts().stream().map(row -> new FinanceAccount(accountId, row)).toList());
            spends.saveAll(snapshot.spends().stream().map(row -> new LoggedSpend(accountId, row)).toList());
            regulars.saveAll(snapshot.regulars().stream().map(row -> new RegularPayment(accountId, row)).toList());
            goals.saveAll(snapshot.goals().stream().map(row -> new SavingsGoal(accountId, row)).toList());

            FinanceSync sync = syncs.findById(accountId).orElseGet(() -> new FinanceSync(accountId, source.name()));
            sync.succeeded(source.name(), now, snapshot.rows(), snapshot.problems());
            syncs.save(sync);
        });
        return new SyncResult(source.name(), now, snapshot.accounts().size(), snapshot.spends().size(),
                snapshot.regulars().size(), snapshot.goals().size(), snapshot.problems());
    }

    /** Creates the tables on the money page that are missing. */
    public List<String> setUpSource() {
        try {
            return source.setUp();
        } catch (FinanceSourceException failed) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, failed.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public FinanceSync lastSync(UUID accountId) {
        return syncs.findById(accountId).orElse(null);
    }
}
