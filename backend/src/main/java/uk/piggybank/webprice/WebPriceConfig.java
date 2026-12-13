package uk.piggybank.webprice;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.http.HttpClient;
import java.time.Duration;

/** Builds the web price reader from its settings. */
@Configuration
public class WebPriceConfig {

    @Bean
    public PolitePageFetcher politePageFetcher(WebPriceSettings settings) {
        HttpClient http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        return new PolitePageFetcher(http, settings.userAgent(), settings.minimumGap(), settings.allowedHosts(),
                duration -> Thread.sleep(duration.toMillis()));
    }

    @Bean
    public WebPriceReader webPriceReader(PolitePageFetcher fetcher, WebPriceSettings settings) {
        return new WebPriceReader(fetcher, settings.selectors());
    }
}
