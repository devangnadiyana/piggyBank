package uk.piggybank.price;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import uk.piggybank.money.Money;

import java.time.Instant;
import java.util.UUID;

/**
 * One price, seen once: "4 pints of milk cost £1.45 at Tesco on 12 December".
 *
 * Rows are only ever added, never changed. That makes the table a faithful history, which is
 * exactly what the deal detector needs.
 */
@Entity
@Table(name = "price_observations")
public class PriceObservation {

    @Id
    private UUID id;

    @Column(name = "product_id", nullable = false)
    private UUID productId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Store store;

    @Column(name = "price_pence", nullable = false)
    private Money price;

    /** The "was" price the shop advertised next to an offer, if there was one. */
    @Column(name = "was_price_pence")
    private Money wasPrice;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PriceSource source;

    @Column(name = "observed_at", nullable = false)
    private Instant observedAt;

    /** Who reported it. Null for prices the app read itself. */
    @Column(name = "reported_by")
    private UUID reportedBy;

    protected PriceObservation() {
    }

    public PriceObservation(UUID productId, Store store, Money price, Money wasPrice,
                            PriceSource source, Instant observedAt, UUID reportedBy) {
        if (price.isNegative()) {
            throw new IllegalArgumentException("A price cannot be negative: " + price);
        }
        this.id = UUID.randomUUID();
        this.productId = productId;
        this.store = store;
        this.price = price;
        this.wasPrice = wasPrice;
        this.source = source;
        this.observedAt = observedAt;
        this.reportedBy = reportedBy;
    }

    public UUID getId() {
        return id;
    }

    public UUID getProductId() {
        return productId;
    }

    public Store getStore() {
        return store;
    }

    public Money getPrice() {
        return price;
    }

    public Money getWasPrice() {
        return wasPrice;
    }

    public PriceSource getSource() {
        return source;
    }

    public Instant getObservedAt() {
        return observedAt;
    }
}
