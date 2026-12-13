package uk.piggybank.webprice;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import uk.piggybank.money.Money;
import uk.piggybank.price.Store;

import java.net.URI;
import java.util.Map;
import java.util.Optional;

/**
 * Reads one product's price from a shop's product page.
 *
 * Each shop lays out its pages differently, so each needs a CSS selector that points at the
 * price, such as ".price" (set in piggybank.web-prices.selectors). Jsoup reads the HTML and
 * finds the first element the selector matches; PriceText takes the price out of its text.
 */
public class WebPriceReader {

    private final PolitePageFetcher fetcher;
    private final Map<Store, String> selectors;

    public WebPriceReader(PolitePageFetcher fetcher, Map<Store, String> selectors) {
        this.fetcher = fetcher;
        this.selectors = selectors;
    }

    public Optional<Money> priceAt(Store store, String url) {
        String selector = selectors.get(store);
        if (selector == null || selector.isBlank()) {
            return Optional.empty();
        }
        URI page;
        try {
            page = URI.create(url);
        } catch (IllegalArgumentException notAnAddress) {
            return Optional.empty();
        }
        return fetcher.fetch(page).flatMap(html -> {
            Element price = Jsoup.parse(html, url).selectFirst(selector);
            return price == null ? Optional.empty() : PriceText.parse(price.text());
        });
    }
}
