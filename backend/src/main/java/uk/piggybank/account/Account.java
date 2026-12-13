package uk.piggybank.account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import uk.piggybank.money.Money;

import java.time.Instant;
import java.util.UUID;

/**
 * One person who uses piggyBank: a row in the accounts table.
 *
 * The password is never stored, only its hash (a one-way scramble), so even someone who copied
 * the database could not log in as anyone.
 */
@Entity
@Table(name = "accounts")
public class Account {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "display_name", nullable = false)
    private String displayName;

    /** How much this person wants to spend on food each week. Null = no budget set. */
    @Column(name = "weekly_food_budget_pence")
    private Money weeklyFoodBudget;

    @Column(name = "briefing_enabled", nullable = false)
    private boolean briefingEnabled;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /** JPA needs an empty constructor to build an object from a row. Nobody else calls it. */
    protected Account() {
    }

    public Account(String email, String passwordHash, String displayName, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.email = email;
        this.passwordHash = passwordHash;
        this.displayName = displayName;
        this.briefingEnabled = true;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getDisplayName() {
        return displayName;
    }

    public Money getWeeklyFoodBudget() {
        return weeklyFoodBudget;
    }

    public void setWeeklyFoodBudget(Money weeklyFoodBudget) {
        this.weeklyFoodBudget = weeklyFoodBudget;
    }

    public boolean isBriefingEnabled() {
        return briefingEnabled;
    }

    public void setBriefingEnabled(boolean briefingEnabled) {
        this.briefingEnabled = briefingEnabled;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
