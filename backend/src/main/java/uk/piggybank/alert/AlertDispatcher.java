package uk.piggybank.alert;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import uk.piggybank.account.DeviceToken;
import uk.piggybank.account.DeviceTokenRepository;

import java.time.Clock;
import java.util.List;

/**
 * The second half of the outbox (see Alert): every 30 seconds, pushes the alerts that have not
 * gone out yet.
 *
 * No database transaction is held open while Expo is being called. Each alert is saved on its own
 * once its push has gone, so a slow push service never blocks the rest of the app.
 */
@Component
public class AlertDispatcher {

    private static final Logger log = LoggerFactory.getLogger(AlertDispatcher.class);

    /** After this many failed pushes an alert stops being retried. It still shows in the app. */
    static final int MAX_ATTEMPTS = 5;

    private final AlertRepository alerts;
    private final DeviceTokenRepository devices;
    private final PushNotifier push;
    private final Clock clock;

    public AlertDispatcher(AlertRepository alerts, DeviceTokenRepository devices, PushNotifier push, Clock clock) {
        this.alerts = alerts;
        this.devices = devices;
        this.push = push;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${piggybank.alerts.dispatch-every:PT30S}")
    public void scheduled() {
        sendPending();
    }

    /** @return how many alerts were dealt with (pushed, or marked done because there is no phone) */
    public int sendPending() {
        List<Alert> pending = alerts.findTop100BySentAtIsNullAndAttemptsLessThanOrderByCreatedAt(MAX_ATTEMPTS);
        int done = 0;
        for (Alert alert : pending) {
            List<String> tokens = devices.findByAccountId(alert.getAccountId()).stream()
                    .map(DeviceToken::getToken)
                    .toList();
            try {
                if (!tokens.isEmpty()) {
                    PushNotifier.PushResult result = push.send(tokens, alert.getTitle(), alert.getBody());
                    if (!result.deadTokens().isEmpty()) {
                        devices.deleteByTokenIn(result.deadTokens());
                    }
                }
                // With no phone registered there is nothing to push; the alert still shows in the app.
                alert.markSent(clock.instant());
                done++;
            } catch (RuntimeException failed) {
                alert.recordFailedAttempt();
                log.warn("Push for alert {} failed (attempt {}): {}", alert.getId(), alert.getAttempts(), failed.getMessage());
            }
            alerts.save(alert);
        }
        return done;
    }
}
