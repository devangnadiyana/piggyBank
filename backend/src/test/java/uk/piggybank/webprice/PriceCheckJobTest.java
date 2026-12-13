package uk.piggybank.webprice;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import uk.piggybank.price.Product;
import uk.piggybank.price.ProductService;
import uk.piggybank.price.Store;
import uk.piggybank.support.Api;
import uk.piggybank.support.IntegrationTest;
import uk.piggybank.support.PretendServer;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The scheduled price check against a pretend shop website on this machine (127.0.0.1 is the only
 * host the test settings allow, and .price is the Tesco selector).
 */
class PriceCheckJobTest extends IntegrationTest {

    @Autowired
    PriceCheckJob job;

    @Autowired
    ProductService products;

    @Autowired
    StoreListingRepository listings;

    private PretendServer shop;

    @BeforeEach
    void start() throws IOException {
        shop = new PretendServer();
        shop.willAnswer("/robots.txt", 200, "text/plain", "User-agent: *\nAllow: /\n");
    }

    @AfterEach
    void stop() {
        shop.close();
    }

    @Test
    void watchedProductsWithAListingGetTheirShelfPriceRecorded() {
        Api watcher = newPerson();
        String name = uniqueProduct("Greek Yoghurt 500g");
        watcher.post("/api/watchlist", Map.of("productName", name));
        Product yoghurt = products.findOrCreate(name);
        shop.willAnswer("/yoghurt", 200, "text/html", "<div><span class=\"price\">£1.30</span></div>");
        listings.save(new StoreListing(yoghurt.getId(), Store.TESCO, shop.url() + "/yoghurt"));

        assertThat(job.checkWatchedProducts()).isPositive();

        Api.Reply history = watcher.get("/api/products/" + yoghurt.getId() + "/prices");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> prices = (List<Map<String, Object>>) history.get("prices");
        assertThat(prices).first().satisfies(price -> {
            assertThat(price.get("price")).isEqualTo("1.30");
            assertThat(price.get("source")).isEqualTo("WEB");
        });
    }

    @Test
    void listingsAreOnlyAcceptedForAllowedShopWebsitesOverHttps() {
        Api person = newPerson();
        String productId = person.post("/api/watchlist", Map.of("productName", uniqueProduct("Oats 1kg"))).string("productId");

        assertThat(person.put("/api/products/" + productId + "/listings/TESCO",
                Map.of("url", "https://evil.example.com/steal")).status()).isEqualTo(400);
        assertThat(person.put("/api/products/" + productId + "/listings/TESCO",
                Map.of("url", "http://127.0.0.1/oats")).status()).isEqualTo(400);   // not https
        assertThat(person.put("/api/products/" + productId + "/listings/TESCO",
                Map.of("url", "https://127.0.0.1/oats")).status()).isEqualTo(200);
    }
}
