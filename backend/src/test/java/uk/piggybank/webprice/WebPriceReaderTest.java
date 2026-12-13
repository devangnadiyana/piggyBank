package uk.piggybank.webprice;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import uk.piggybank.money.Money;
import uk.piggybank.price.Store;
import uk.piggybank.support.PretendServer;

import java.io.IOException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class WebPriceReaderTest {

    private PretendServer shop;
    private WebPriceReader reader;

    @BeforeEach
    void start() throws IOException {
        shop = new PretendServer();
        PolitePageFetcher fetcher = new PolitePageFetcher(HttpClient.newHttpClient(), "piggyBank/0.1", Duration.ZERO,
                Set.of("127.0.0.1"), wait -> { });
        reader = new WebPriceReader(fetcher, Map.of(Store.TESCO, ".price-now"));
    }

    @AfterEach
    void stop() {
        shop.close();
    }

    @Test
    void thePriceIsReadFromTheElementTheShopsSelectorPointsAt() {
        shop.willAnswer("/milk", 200, "text/html", """
                <html><body>
                  <span class="price-was">Was £1.60</span>
                  <span class="price-now">Clubcard Price £1.35</span>
                </body></html>""");

        assertThat(reader.priceAt(Store.TESCO, shop.url() + "/milk")).contains(Money.ofPence(135));
    }

    @Test
    void aShopWithNoSelectorIsNotFetchedAtAll() {
        assertThat(reader.priceAt(Store.ALDI, shop.url() + "/milk")).isEmpty();
        assertThat(shop.calls()).isZero();
    }

    @Test
    void aPageWithoutThePriceElementGivesNothing() {
        shop.willAnswer("/milk", 200, "text/html", "<p>Out of stock</p>");

        assertThat(reader.priceAt(Store.TESCO, shop.url() + "/milk")).isEmpty();
    }
}
