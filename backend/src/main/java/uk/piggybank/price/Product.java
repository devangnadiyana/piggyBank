package uk.piggybank.price;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

/**
 * Something people buy, such as "Semi Skimmed Milk 4 Pints". Shared by every account: when one
 * person's receipt shows a price, it becomes part of everyone's price history for that product.
 */
@Entity
@Table(name = "products")
public class Product {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String name;

    /** The name boiled down for matching. Unique, so one product is never stored twice. */
    @Column(name = "normalised_name", nullable = false, unique = true)
    private String normalisedName;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Product() {
    }

    public Product(String name, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.name = name.strip();
        this.normalisedName = normalise(name);
        this.createdAt = createdAt;
    }

    /**
     * Lower case, with anything that is not a letter, digit, "." or "%" turned into one space:
     * "Semi-Skimmed  MILK (4 pints)" becomes "semi skimmed milk 4 pints".
     */
    public static String normalise(String name) {
        return name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9.%]+", " ").strip();
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getNormalisedName() {
        return normalisedName;
    }
}
