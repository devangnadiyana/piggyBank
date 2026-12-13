package uk.piggybank.webprice;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import uk.piggybank.money.Money;
import uk.piggybank.price.PriceService;
import uk.piggybank.price.PriceSource;
import uk.piggybank.watch.WatchItemRepository;

import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Every six hours, reads the shelf price of every product someone is watching, from each shop
 * page it has a listing for, and records it. Recording a price is what triggers alerts, so this
 * job is what turns "watching" into "being told".
 *
 * Only products someone watches are checked: no request is made that nobody needs.
 */
@Component
public class PriceCheckJob {

    private static final Logger log = LoggerFactory.getLogger(PriceCheckJob.class);

    private final WebPriceSettings settings;
    private final WatchItemRepository watchItems;
    private final StoreListingRepository listings;
    private final WebPriceReader reader;
    private final PriceService prices;
    private final Clock clock;

    public PriceCheckJob(WebPriceSettings settings, WatchItemRepository watchItems, StoreListingRepository listings,
                         WebPriceReader reader, PriceService prices, Clock clock) {
        this.settings = settings;
        this.watchItems = watchItems;
        this.listings = listings;
        this.reader = reader;
        this.prices = prices;
        this.clock = clock;
    }

    @Scheduled(cron = "${piggybank.web-prices.cron:0 0 */6 * * *}", zone = "Europe/London")
    public void scheduled() {
        if (settings.enabled()) {
            int recorded = checkWatchedProducts();
            log.info("Web price check recorded {} price(s)", recorded);
        }
    }

    /** @return how many prices were recorded */
    public int checkWatchedProducts() {
        List<UUID> watched = watchItems.findWatchedProductIds();
        if (watched.isEmpty()) {
            return 0;
        }
        int recorded = 0;
        for (StoreListing listing : listings.findByProductIdIn(watched)) {
            Optional<Money> price = reader.priceAt(listing.getStore(), listing.getUrl());
            if (price.isPresent()) {
                prices.record(listing.getProductId(), listing.getStore(), price.get(), null,
                        PriceSource.WEB, clock.instant(), null);
                recorded++;
            }
        }
        return recorded;
    }
}
