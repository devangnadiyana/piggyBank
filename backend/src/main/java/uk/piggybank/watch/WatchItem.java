package uk.piggybank.watch;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import uk.piggybank.money.Money;

import java.time.Instant;
import java.util.UUID;

/**
 * "Tell me when this gets cheaper." One product on one person's watchlist, with an optional
 * target price.
 */
@Entity
@Table(name = "watch_items")
public class WatchItem {

    @Id
    private UUID id;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Column(name = "product_id", nullable = false)
    private UUID productId;

    /** Alert when the price is at or below this. Null = alert on any genuine drop. */
    @Column(name = "target_price_pence")
    private Money targetPrice;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected WatchItem() {
    }

    public WatchItem(UUID accountId, UUID productId, Money targetPrice, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.accountId = accountId;
        this.productId = productId;
        this.targetPrice = targetPrice;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getAccountId() {
        return accountId;
    }

    public UUID getProductId() {
        return productId;
    }

    public Money getTargetPrice() {
        return targetPrice;
    }

    public void setTargetPrice(Money targetPrice) {
        this.targetPrice = targetPrice;
    }
}
