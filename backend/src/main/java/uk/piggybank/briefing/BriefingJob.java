package uk.piggybank.briefing;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import uk.piggybank.account.Account;
import uk.piggybank.account.AccountRepository;
import uk.piggybank.alert.AlertKind;
import uk.piggybank.alert.AlertService;

/**
 * At 7am UK time, writes each person's briefing and saves it as an alert. AlertDispatcher then
 * pushes it like any other alert.
 */
@Component
public class BriefingJob {

    private static final Logger log = LoggerFactory.getLogger(BriefingJob.class);

    private final AccountRepository accounts;
    private final BriefingService briefings;
    private final AlertService alerts;

    public BriefingJob(AccountRepository accounts, BriefingService briefings, AlertService alerts) {
        this.accounts = accounts;
        this.briefings = briefings;
        this.alerts = alerts;
    }

    @Scheduled(cron = "${piggybank.briefing.cron:0 0 7 * * *}", zone = "Europe/London")
    public void scheduled() {
        log.info("Sent {} morning briefing(s)", sendAll());
    }

    /** @return how many briefings were saved */
    public int sendAll() {
        int sent = 0;
        for (Account account : accounts.findByBriefingEnabledTrue()) {
            try {
                alerts.notify(account.getId(), AlertKind.BRIEFING, "Your piggyBank morning briefing",
                        briefings.compose(account.getId()));
                sent++;
            } catch (RuntimeException failed) {
                // One person's problem must not stop everyone else's briefing.
                log.warn("Briefing for account {} failed: {}", account.getId(), failed.getMessage());
            }
        }
        return sent;
    }
}
