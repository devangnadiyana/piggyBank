package uk.piggybank.webprice;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import uk.piggybank.price.Store;

import java.time.Duration;
import java.util.Map;
import java.util.Set;

/**
 * The settings under piggybank.web-prices, read into one typed object at start-up.
 *
 * @param enabled      off by default: check a shop's terms of use before reading its pages
 * @param allowedHosts the only hosts the reader may ever contact, such as www.example-shop.co.uk
 * @param userAgent    how the reader introduces itself, with a link so a site owner can see who it is
 * @param minimumGap   the least time between two requests to the same host
 * @param selectors    for each shop, the CSS selector that finds the price on a product page
 */
@ConfigurationProperties("piggybank.web-prices")
public record WebPriceSettings(
        @DefaultValue("false") boolean enabled,
        @DefaultValue Set<String> allowedHosts,
        @DefaultValue("piggyBank/0.1") String userAgent,
        @DefaultValue("PT10S") Duration minimumGap,
        @DefaultValue Map<Store, String> selectors) {
}
