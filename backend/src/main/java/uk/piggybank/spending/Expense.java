package uk.piggybank.spending;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import uk.piggybank.money.Money;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Spending typed in by hand: a coffee, a meal deal, a bus fare paid on board. */
@Entity
@Table(name = "expenses")
public class Expense {

    @Id
    private UUID id;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ExpenseCategory category;

    @Column(nullable = false)
    private String description;

    @Column(name = "amount_pence", nullable = false)
    private Money amount;

    @Column(name = "spent_on", nullable = false)
    private LocalDate spentOn;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Expense() {
    }

    public Expense(UUID accountId, ExpenseCategory category, String description, Money amount,
                   LocalDate spentOn, Instant createdAt) {
        if (amount.isNegative()) {
            throw new IllegalArgumentException("Spending cannot be negative: " + amount);
        }
        this.id = UUID.randomUUID();
        this.accountId = accountId;
        this.category = category;
        this.description = description;
        this.amount = amount;
        this.spentOn = spentOn;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getAccountId() {
        return accountId;
    }

    public ExpenseCategory getCategory() {
        return category;
    }

    public String getDescription() {
        return description;
    }

    public Money getAmount() {
        return amount;
    }

    public LocalDate getSpentOn() {
        return spentOn;
    }
}
