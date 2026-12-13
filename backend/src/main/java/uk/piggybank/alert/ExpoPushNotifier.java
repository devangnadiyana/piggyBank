package uk.piggybank.alert;

import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Sends push notifications through Expo's push service, which passes them to Apple (iPhone) and
 * Google (Android). One HTTP call carries up to 100 notifications.
 *
 * Expo answers with one "ticket" per notification, in the same order. A ticket with the error
 * DeviceNotRegistered means that phone has gone, so its token is handed back to be deleted.
 *
 * https://docs.expo.dev/push-notifications/sending-notifications/
 */
public class ExpoPushNotifier implements PushNotifier {

    static final int BATCH_SIZE = 100;

    private final RestClient http;
    private final String baseUrl;
    private final String accessToken;

    public ExpoPushNotifier(RestClient http, String baseUrl, String accessToken) {
        this.http = http;
        this.baseUrl = baseUrl;
        this.accessToken = accessToken;
    }

    @Override
    @SuppressWarnings("unchecked")
    public PushResult send(List<String> deviceTokens, String title, String body) {
        int delivered = 0;
        List<String> dead = new ArrayList<>();

        for (int start = 0; start < deviceTokens.size(); start += BATCH_SIZE) {
            List<String> batch = deviceTokens.subList(start, Math.min(start + BATCH_SIZE, deviceTokens.size()));
            List<Map<String, Object>> messages = new ArrayList<>();
            for (String token : batch) {
                Map<String, Object> message = new LinkedHashMap<>();
                message.put("to", token);
                message.put("title", title);
                message.put("body", body);
                message.put("sound", "default");
                messages.add(message);
            }

            RestClient.RequestBodySpec request = http.post()
                    .uri(baseUrl + "/--/api/v2/push/send")
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON);
            if (accessToken != null && !accessToken.isBlank()) {
                request = request.header("Authorization", "Bearer " + accessToken);
            }
            // An HTTP error throws here. AlertDispatcher catches it and tries again later.
            Map<String, Object> response = request.body(messages).retrieve().body(Map.class);

            if (response != null && response.get("data") instanceof List<?> tickets) {
                for (int i = 0; i < tickets.size() && i < batch.size(); i++) {
                    if (!(tickets.get(i) instanceof Map<?, ?> ticket)) {
                        continue;
                    }
                    if ("ok".equals(ticket.get("status"))) {
                        delivered++;
                    } else if (ticket.get("details") instanceof Map<?, ?> details
                            && "DeviceNotRegistered".equals(details.get("error"))) {
                        dead.add(batch.get(i));
                    }
                }
            }
        }
        return new PushResult(delivered, dead);
    }
}
