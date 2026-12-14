package uk.piggybank.finance;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Reads the owner's money page every so often (15 minutes by default), so the outlook stays current. */
@Component
public class FinanceSyncJob {

    private static final Logger log = LoggerFactory.getLogger(FinanceSyncJob.class);

    private final FinanceOwner owner;
    private final FinanceSyncService sync;

    public FinanceSyncJob(FinanceOwner owner, FinanceSyncService sync) {
        this.owner = owner;
        this.sync = sync;
    }

    @Scheduled(initialDelayString = "PT20S", fixedDelayString = "${piggybank.finance.sync-every:PT15M}")
    public void scheduled() {
        owner.id().ifPresent(accountId -> {
            try {
                FinanceSyncService.SyncResult result = sync.sync(accountId);
                log.info("Read the money page from {}: {} spends, {} problems", result.source(), result.spends(), result.problems().size());
            } catch (ResponseStatusException failed) {
                // Already recorded with the sync; the next run tries again.
            }
        });
    }
}
