package uk.piggybank.webprice;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import uk.piggybank.price.Store;

import java.util.UUID;

/** Where one shop shows one product's price on the web. */
@Entity
@Table(name = "store_listings")
public class StoreListing {

    @Id
    private UUID id;

    @Column(name = "product_id", nullable = false)
    private UUID productId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Store store;

    @Column(nullable = false)
    private String url;

    protected StoreListing() {
    }

    public StoreListing(UUID productId, Store store, String url) {
        this.id = UUID.randomUUID();
        this.productId = productId;
        this.store = store;
        this.url = url;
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

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }
}
