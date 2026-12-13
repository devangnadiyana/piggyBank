package uk.piggybank.watch;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import uk.piggybank.money.Amounts;
import uk.piggybank.money.Money;
import uk.piggybank.price.DealVerdict;
import uk.piggybank.price.PriceObservation;
import uk.piggybank.price.PriceService;
import uk.piggybank.price.Product;
import uk.piggybank.price.ProductService;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class WatchlistService {

    /** One watched product with its newest price and what the deal detector thinks of it. */
    public record WatchView(UUID id, UUID productId, String productName, String targetPrice,
                            String latestPrice, String latestStore, Instant latestSeenAt,
                            DealVerdict.Kind verdict, String summary) {
    }

    private final WatchItemRepository watchItems;
    private final ProductService products;
    private final PriceService prices;
    private final Clock clock;

    public WatchlistService(WatchItemRepository watchItems, ProductService products, PriceService prices, Clock clock) {
        this.watchItems = watchItems;
        this.products = products;
        this.prices = prices;
        this.clock = clock;
    }

    /** Watches a product, or changes the target price if it is already on the list. */
    @Transactional
    public WatchView watch(UUID accountId, String productName, Money targetPrice) {
        Product product = products.findOrCreate(productName);
        WatchItem item = watchItems.findByAccountIdAndProductId(accountId, product.getId())
                .orElseGet(() -> watchItems.save(new WatchItem(accountId, product.getId(), targetPrice, clock.instant())));
        item.setTargetPrice(targetPrice);
        return view(item, product);
    }

    @Transactional(readOnly = true)
    public List<WatchView> list(UUID accountId) {
        return watchItems.findByAccountIdOrderByCreatedAt(accountId).stream()
                .map(item -> view(item, products.require(item.getProductId())))
                .toList();
    }

    @Transactional
    public void unwatch(UUID accountId, UUID itemId) {
        WatchItem item = watchItems.findByIdAndAccountId(itemId, accountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "That is not on your watchlist."));
        watchItems.delete(item);
    }

    private WatchView view(WatchItem item, Product product) {
        PriceObservation latest = prices.latest(product.getId()).orElse(null);
        if (latest == null) {
            return new WatchView(item.getId(), product.getId(), product.getName(), Amounts.plain(item.getTargetPrice()),
                    null, null, null, null, "No price seen yet. Upload a receipt or report a price to start its history.");
        }
        DealVerdict verdict = prices.judge(latest);
        return new WatchView(item.getId(), product.getId(), product.getName(), Amounts.plain(item.getTargetPrice()),
                latest.getPrice().toPlainString(), latest.getStore().displayName(), latest.getObservedAt(),
                verdict.kind(), verdict.describe());
    }
}
