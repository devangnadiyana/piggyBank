package uk.piggybank.alert;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * The offline stand-in for push notifications: writes each one to the log instead of sending it.
 * No key, no phone and no cost, so the whole alert flow can run on a laptop or in a test.
 */
public class LoggingPushNotifier implements PushNotifier {

    private static final Logger log = LoggerFactory.getLogger(LoggingPushNotifier.class);

    @Override
    public PushResult send(List<String> deviceTokens, String title, String body) {
        log.info("Push to {} device(s): {} | {}", deviceTokens.size(), title, body);
        return new PushResult(deviceTokens.size(), List.of());
    }
}
