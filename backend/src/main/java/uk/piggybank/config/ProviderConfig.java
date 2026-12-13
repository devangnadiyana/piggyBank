package uk.piggybank.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;
import uk.piggybank.alert.ExpoPushNotifier;
import uk.piggybank.alert.LoggingPushNotifier;
import uk.piggybank.alert.PushNotifier;

/**
 * Decides which outside services the app runs with.
 *
 * With piggybank.offline=true it uses the stand-ins: push notifications are written to the log.
 * No keys are needed and nothing costs money, which is how it runs on a laptop and in the tests.
 * With offline=false it uses the real services: Expo for push notifications.
 */
@Configuration
public class ProviderConfig {

    @Bean
    public PushNotifier pushNotifier(@Value("${piggybank.offline:true}") boolean offline,
                                     @Value("${piggybank.expo.url:https://exp.host}") String url,
                                     @Value("${piggybank.expo.access-token:}") String accessToken,
                                     RestClient http) {
        return offline ? new LoggingPushNotifier() : new ExpoPushNotifier(http, url, accessToken);
    }
}
