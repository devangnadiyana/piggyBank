package uk.piggybank.alert;

import java.util.List;

/**
 * Something that can put a notification on people's phones. The rest of the app talks to this,
 * never to Expo directly.
 *
 *   ExpoPushNotifier     the real one: sends through Expo's push service to iPhone and Android
 *   LoggingPushNotifier  a stand-in that writes to the log, for offline running and the tests
 *
 * ProviderConfig picks which one runs.
 */
public interface PushNotifier {

    /**
     * Sends one notification to each device.
     *
     * @return what happened, including the devices the push service says no longer exist (the
     *         app was deleted, say), so they can be forgotten
     */
    PushResult send(List<String> deviceTokens, String title, String body);

    record PushResult(int delivered, List<String> deadTokens) {
    }
}
