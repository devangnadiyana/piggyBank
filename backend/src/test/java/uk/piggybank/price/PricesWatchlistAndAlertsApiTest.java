package uk.piggybank.price;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import uk.piggybank.alert.AlertDispatcher;
import uk.piggybank.support.Api;
import uk.piggybank.support.IntegrationTest;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The price watcher end to end: people report prices, the history builds up, the deal detector
 * judges each new price, and people watching the product get one alert per genuine drop.
 */
class PricesWatchlistAndAlertsApiTest extends IntegrationTest {

    @Autowired
    AlertDispatcher dispatcher;

    private static Api.Reply report(Api person, String product, String price) {
        return person.post("/api/prices", Map.of("productName", product, "store", "Tesco", "price", price));
    }

    private static String query(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }

    @Test
    void eachReportedPriceIsJudgedAgainstTheHistoryBeforeIt() {
        Api shopper = newPerson();
        String milk = uniqueProduct("Semi Skimmed Milk 4 Pints");

        for (int i = 0; i < 3; i++) {
            Api.Reply usual = report(shopper, milk, "1.40");
            assertThat(usual.status()).isEqualTo(201);
            @SuppressWarnings("unchecked")
            Map<String, Object> verdict = (Map<String, Object>) usual.get("verdict");
            assertThat(verdict.get("kind")).isEqualTo("NOT_ENOUGH_HISTORY");
        }

        Api.Reply drop = report(shopper, milk, "1.10");
        @SuppressWarnings("unchecked")
        Map<String, Object> verdict = (Map<String, Object>) drop.get("verdict");
        assertThat(verdict.get("kind")).isEqualTo("GENUINE_DROP");
        assertThat(verdict.get("usualPrice")).isEqualTo("1.40");
        assertThat(verdict.get("percentBelowUsual")).isEqualTo("21.4");
        assertThat(verdict.get("summary")).isEqualTo("£1.10, 21.4% below its usual £1.40.");

        String productId = drop.string("productId");
        Api.Reply history = shopper.get("/api/products/" + productId + "/prices");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> prices = (List<Map<String, Object>>) history.get("prices");
        assertThat(prices).hasSize(4);
        assertThat(prices.getFirst()).containsEntry("price", "1.10").containsEntry("store", "Tesco").containsEntry("source", "MANUAL");

        Api.Reply found = shopper.getList("/api/products?query=" + query(milk));
        assertThat(found.list()).singleElement().satisfies(product -> assertThat(product.get("id")).isEqualTo(productId));
    }

    @Test
    void aWatcherIsAlertedOnceForAGenuineDropAndNotAgainWithinTheCoolDown() {
        Api watcher = newPerson();
        Api shopper = newPerson();
        String bread = uniqueProduct("Hovis Granary 800g");

        assertThat(watcher.post("/api/watchlist", Map.of("productName", bread)).status()).isEqualTo(201);
        report(shopper, bread, "1.60");
        report(shopper, bread, "1.60");
        report(shopper, bread, "1.65");
        assertThat(watcher.getList("/api/alerts").list()).isEmpty();   // usual prices: nothing to say

        report(shopper, bread, "1.20");   // 25% below usual
        report(shopper, bread, "1.15");   // still a drop, but within the cool-down

        List<Map<String, Object>> alerts = watcher.getList("/api/alerts").list();
        assertThat(alerts).singleElement().satisfies(alert -> {
            assertThat(alert.get("kind")).isEqualTo("PRICE_DROP");
            assertThat((String) alert.get("title")).isEqualTo(bread + " is £1.20 at Tesco");
            assertThat((String) alert.get("body")).contains("25% below its usual £1.60");
        });
        assertThat(shopper.getList("/api/alerts").list()).isEmpty();   // the shopper watches nothing
    }

    @Test
    void reachingATargetPriceAlertsEvenWithoutHistory() {
        Api watcher = newPerson();
        String eggs = uniqueProduct("Free Range Eggs 6 Pack");
        watcher.post("/api/watchlist", Map.of("productName", eggs, "targetPrice", "1.20"));

        report(newPerson(), eggs, "1.20");

        assertThat(watcher.getList("/api/alerts").list()).singleElement()
                .satisfies(alert -> assertThat(alert.get("kind")).isEqualTo("TARGET_REACHED"));
    }

    @Test
    void theWatchlistShowsTheNewestPriceAndWhatItMeans() {
        Api watcher = newPerson();
        String bananas = uniqueProduct("Bananas 5 Pack");
        Api.Reply added = watcher.post("/api/watchlist", Map.of("productName", bananas, "targetPrice", "0.75"));
        assertThat(added.get("latestPrice")).isNull();
        assertThat(added.string("summary")).contains("No price seen yet");

        report(newPerson(), bananas, "0.89");

        assertThat(watcher.getList("/api/watchlist").list()).singleElement().satisfies(item -> {
            assertThat(item.get("productName")).isEqualTo(bananas);
            assertThat(item.get("latestPrice")).isEqualTo("0.89");
            assertThat(item.get("latestStore")).isEqualTo("Tesco");
            assertThat(item.get("targetPrice")).isEqualTo("0.75");
            assertThat(item.get("verdict")).isEqualTo("NOT_ENOUGH_HISTORY");
        });
    }

    @Test
    void onlyTheOwnerCanRemoveAWatchlistItem() {
        Api owner = newPerson();
        String itemId = owner.post("/api/watchlist", Map.of("productName", uniqueProduct("Butter 250g"))).string("id");

        assertThat(newPerson().delete("/api/watchlist/" + itemId).status()).isEqualTo(404);
        assertThat(owner.delete("/api/watchlist/" + itemId).status()).isEqualTo(204);
        assertThat(owner.getList("/api/watchlist").list()).isEmpty();
    }

    @Test
    void waitingAlertsArePushedToTheWatchersPhoneAndMarkedAsSent() {
        Api watcher = newPerson();
        watcher.post("/api/devices", Map.of("token", "ExponentPushToken[" + UUID.randomUUID() + "]"));
        String cheese = uniqueProduct("Mature Cheddar 400g");
        watcher.post("/api/watchlist", Map.of("productName", cheese, "targetPrice", "3.00"));
        report(newPerson(), cheese, "2.75");
        assertThat(watcher.getList("/api/alerts").list().getFirst().get("pushed")).isEqualTo(false);

        // Each run sends the oldest 100 waiting alerts, and other tests leave alerts waiting in the
        // same database, so keep sending until nothing is left, as the scheduled job would.
        int sent;
        do {
            sent = dispatcher.sendPending();
        } while (sent > 0);

        assertThat(watcher.getList("/api/alerts").list().getFirst().get("pushed")).isEqualTo(true);
    }

    @Test
    void impossiblePricesAreRefused() {
        Api shopper = newPerson();

        assertThat(report(shopper, uniqueProduct("Tea"), "-1.00").status()).isEqualTo(400);
        assertThat(report(shopper, uniqueProduct("Tea"), "1.234").status()).isEqualTo(400);
        assertThat(report(shopper, "!!!", "1.00").status()).isEqualTo(400);
    }
}
