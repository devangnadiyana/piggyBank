package uk.piggybank.webprice;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import uk.piggybank.support.PretendServer;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The fetcher against a pretend shop website on this machine, with a robots.txt the test writes.
 * The "sleeper" only records how long it was asked to wait, so the tests never really wait.
 */
class PolitePageFetcherTest {

    private PretendServer shop;
    private final List<Duration> waits = new ArrayList<>();

    @BeforeEach
    void start() throws IOException {
        shop = new PretendServer();
    }

    @AfterEach
    void stop() {
        shop.close();
    }

    private PolitePageFetcher fetcher(Set<String> allowedHosts, Duration gap) {
        return new PolitePageFetcher(HttpClient.newHttpClient(), "piggyBank/0.1 (+https://example.org)", gap,
                allowedHosts, waits::add);
    }

    @Test
    void aPageTheSiteAllowsIsFetchedAndTheRobotSaysWhoItIs() {
        shop.willAnswer("/robots.txt", 200, "text/plain", "User-agent: *\nDisallow: /basket\n");
        shop.willAnswer("/products/milk", 200, "text/html", "<p class=price>£1.45</p>");

        var page = fetcher(Set.of("127.0.0.1"), Duration.ZERO).fetch(URI.create(shop.url() + "/products/milk"));

        assertThat(page).contains("<p class=price>£1.45</p>");
        assertThat(shop.header("User-Agent")).startsWith("piggyBank/0.1");
    }

    @Test
    void aPathRobotsTxtForbidsIsNeverFetched() {
        shop.willAnswer("/robots.txt", 200, "text/plain", "User-agent: *\nDisallow: /products/\n");
        shop.willAnswer("/products/milk", 200, "text/html", "<p>£1.45</p>");

        var page = fetcher(Set.of("127.0.0.1"), Duration.ZERO).fetch(URI.create(shop.url() + "/products/milk"));

        assertThat(page).isEmpty();
        assertThat(shop.calls("/robots.txt")).isEqualTo(1);
        assertThat(shop.calls("/products/milk")).isZero();
    }

    @Test
    void rulesForThisRobotByNameAreObeyedToo() {
        shop.willAnswer("/robots.txt", 200, "text/plain", "User-agent: piggybank\nDisallow: /\n\nUser-agent: *\nAllow: /\n");
        shop.willAnswer("/products/milk", 200, "text/html", "<p>£1.45</p>");

        assertThat(fetcher(Set.of("127.0.0.1"), Duration.ZERO).fetch(URI.create(shop.url() + "/products/milk"))).isEmpty();
    }

    @Test
    void aHostNotOnTheListIsNeverContacted() {
        var page = fetcher(Set.of("www.example-shop.co.uk"), Duration.ZERO).fetch(URI.create(shop.url() + "/products/milk"));

        assertThat(page).isEmpty();
        assertThat(shop.calls()).isZero();
    }

    @Test
    void aSiteWithNoRobotsTxtCanBeRead() {
        shop.willAnswer("/products/milk", 200, "text/html", "<p>£1.45</p>");   // robots.txt falls to the default 404

        assertThat(fetcher(Set.of("127.0.0.1"), Duration.ZERO).fetch(URI.create(shop.url() + "/products/milk"))).isPresent();
    }

    @Test
    void itWaitsBetweenRequestsToTheSameSite() {
        shop.willAnswer("/products/milk", 200, "text/html", "<p>£1.45</p>");
        PolitePageFetcher fetcher = fetcher(Set.of("127.0.0.1"), Duration.ofSeconds(5));

        fetcher.fetch(URI.create(shop.url() + "/products/milk"));   // robots.txt, then the page

        // The first request (robots.txt) did not wait; the page waited for most of the 5 seconds.
        assertThat(waits).singleElement().satisfies(wait -> assertThat(wait).isGreaterThan(Duration.ofSeconds(4)));
    }

    @Test
    void aSiteAskingForMoreThanAMinuteBetweenRequestsIsSkipped() {
        shop.willAnswer("/robots.txt", 200, "text/plain", "User-agent: *\nCrawl-delay: 3600\n");
        shop.willAnswer("/products/milk", 200, "text/html", "<p>£1.45</p>");

        assertThat(fetcher(Set.of("127.0.0.1"), Duration.ZERO).fetch(URI.create(shop.url() + "/products/milk"))).isEmpty();
        assertThat(shop.calls("/products/milk")).isZero();
    }
}
