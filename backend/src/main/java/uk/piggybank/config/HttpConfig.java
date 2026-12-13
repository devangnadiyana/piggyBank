package uk.piggybank.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

/**
 * One HTTP client for every outside service (Anthropic, Expo).
 *
 * It gives up after 10 seconds if it cannot connect and after 60 if no answer comes back, so one
 * stuck call cannot leave a request hanging for ever.
 */
@Configuration
public class HttpConfig {

    @Bean
    public RestClient http() {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(client);
        factory.setReadTimeout(Duration.ofSeconds(60));
        return RestClient.builder().requestFactory(factory).build();
    }
}
