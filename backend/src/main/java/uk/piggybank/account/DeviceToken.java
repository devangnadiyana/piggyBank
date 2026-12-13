package uk.piggybank.account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * A phone that wants push notifications. The token comes from Expo on the phone and looks like
 * ExponentPushToken[xxxxxxxx]. One person can have several phones.
 */
@Entity
@Table(name = "device_tokens")
public class DeviceToken {

    @Id
    private UUID id;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Column(nullable = false, unique = true)
    private String token;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected DeviceToken() {
    }

    public DeviceToken(UUID accountId, String token, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.accountId = accountId;
        this.token = token;
        this.createdAt = createdAt;
    }

    public UUID getAccountId() {
        return accountId;
    }

    /** A phone that changes hands moves to the account that registered it last. */
    public void moveTo(UUID newAccountId) {
        this.accountId = newAccountId;
    }

    public String getToken() {
        return token;
    }
}
