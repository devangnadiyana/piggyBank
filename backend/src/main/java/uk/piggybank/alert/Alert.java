package uk.piggybank.alert;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * A message for one person: a price drop, a target reached, or the morning briefing.
 *
 * Saving the alert and pushing it to a phone are two separate steps. The alert is saved in the
 * same transaction as whatever caused it, with sentAt empty. AlertDispatcher then pushes every
 * alert whose sentAt is empty and fills it in. If a push fails, sentAt stays empty and the next
 * round tries again. This is the "transactional outbox" pattern: an alert can never be lost
 * because a phone or Expo was briefly unreachable.
 */
@Entity
@Table(name = "alerts")
public class Alert {

    public static final int TITLE_LIMIT = 120;
    public static final int BODY_LIMIT = 1000;

    @Id
    private UUID id;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Column(name = "product_id")
    private UUID productId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AlertKind kind;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String body;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(nullable = false)
    private int attempts;

    protected Alert() {
    }

    public Alert(UUID accountId, UUID productId, AlertKind kind, String title, String body, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.accountId = accountId;
        this.productId = productId;
        this.kind = kind;
        this.title = shorten(title, TITLE_LIMIT);
        this.body = shorten(body, BODY_LIMIT);
        this.createdAt = createdAt;
    }

    /** Keeps text inside its column, ending with "..." when something had to be cut. */
    static String shorten(String text, int limit) {
        return text.length() <= limit ? text : text.substring(0, limit - 3) + "...";
    }

    public void markSent(Instant when) {
        this.sentAt = when;
    }

    public void recordFailedAttempt() {
        this.attempts++;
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

    public AlertKind getKind() {
        return kind;
    }

    public String getTitle() {
        return title;
    }

    public String getBody() {
        return body;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getSentAt() {
        return sentAt;
    }

    public int getAttempts() {
        return attempts;
    }
}
