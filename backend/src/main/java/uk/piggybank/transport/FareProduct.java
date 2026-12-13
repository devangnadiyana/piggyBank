package uk.piggybank.transport;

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
 * A bus ticket someone can buy, with its price: "Go North East, Day ticket, £5.20".
 *
 * In version 1 each person enters the fares for the buses they use, so the calculator works
 * with real prices from day one. Importing every operator's fares from the Bus Open Data
 * Service is the next step.
 */
@Entity
@Table(name = "fare_products")
public class FareProduct {

    @Id
    private UUID id;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Column(nullable = false)
    private String operator;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private FareKind kind;

    @Column(name = "price_pence", nullable = false)
    private Money price;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected FareProduct() {
    }

    public FareProduct(UUID accountId, String operator, String name, FareKind kind, Money price, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.accountId = accountId;
        this.operator = operator;
        this.name = name;
        this.kind = kind;
        this.price = price;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getAccountId() {
        return accountId;
    }

    public String getOperator() {
        return operator;
    }

    public String getName() {
        return name;
    }

    public FareKind getKind() {
        return kind;
    }

    public Money getPrice() {
        return price;
    }
}
