package uk.piggybank.alert;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uk.piggybank.money.Money;
import uk.piggybank.price.PriceRecorded;
import uk.piggybank.price.Product;
import uk.piggybank.price.ProductRepository;
import uk.piggybank.watch.WatchItem;
import uk.piggybank.watch.WatchItemRepository;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Decides who to tell about what.
 */
@Service
public class AlertService {

    /** A price seen longer ago than this is history, not news: an old receipt alerts nobody. */
    static final Duration NEWS = Duration.ofHours(48);

    private final AlertRepository alerts;
    private final WatchItemRepository watchItems;
    private final ProductRepository products;
    private final Clock clock;
    private final Duration cooldown;

    public AlertService(AlertRepository alerts, WatchItemRepository watchItems, ProductRepository products,
                        Clock clock, @Value("${piggybank.alerts.cooldown:P3D}") Duration cooldown) {
        this.alerts = alerts;
        this.watchItems = watchItems;
        this.products = products;
        this.clock = clock;
        this.cooldown = cooldown;
    }

    /**
     * Runs every time a price is recorded, inside the same transaction. For each person watching
     * the product, it saves an alert when the price reached their target or is a genuine drop,
     * unless they were already told about this product within the cool-down period.
     */
    @EventListener
    public void onPriceRecorded(PriceRecorded event) {
        Instant now = clock.instant();
        if (event.observedAt().isBefore(now.minus(NEWS))) {
            return;
        }
        List<WatchItem> watchers = watchItems.findByProductId(event.productId());
        if (watchers.isEmpty()) {
            return;
        }
        String productName = products.findById(event.productId()).map(Product::getName).orElse("A product you watch");

        for (WatchItem watch : watchers) {
            Money target = watch.getTargetPrice();
            boolean targetReached = target != null && !event.price().isGreaterThan(target);
            if (!targetReached && !event.verdict().isGenuineDrop()) {
                continue;
            }
            if (alerts.existsByAccountIdAndProductIdAndCreatedAtAfter(watch.getAccountId(), event.productId(), now.minus(cooldown))) {
                continue;   // told them recently: one alert, not a stream of them
            }
            String title = productName + " is " + event.price() + " at " + event.store().displayName();
            String body = targetReached
                    ? "That is at or below your target of " + target + ". " + event.verdict().describe()
                    : event.verdict().describe();
            alerts.save(new Alert(watch.getAccountId(), event.productId(),
                    targetReached ? AlertKind.TARGET_REACHED : AlertKind.PRICE_DROP, title, body, now));
        }
    }

    /** Saves an alert that is not about a product, such as the morning briefing. */
    @Transactional
    public Alert notify(UUID accountId, AlertKind kind, String title, String body) {
        return alerts.save(new Alert(accountId, null, kind, title, body, clock.instant()));
    }

    @Transactional(readOnly = true)
    public List<Alert> recent(UUID accountId) {
        return alerts.findTop50ByAccountIdOrderByCreatedAtDesc(accountId);
    }
}
