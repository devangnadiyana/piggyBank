package uk.piggybank.finance;

import jakarta.persistence.Column;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Transient;
import org.springframework.data.domain.Persistable;

import java.util.UUID;

/**
 * A row copied from a money source (a Notion table) for one person.
 *
 * Why Persistable: piggyBank makes its own ids (UUID.randomUUID()), so Spring Data cannot tell a
 * new row from a stored one by looking for a missing id. Without help it calls merge(), which
 * first SELECTs every row to see whether it exists. A sync writes hundreds of rows, so each row
 * says itself whether it is new: true until it has been saved or loaded.
 */
@MappedSuperclass
public abstract class SyncedRow implements Persistable<UUID> {

    @Id
    private UUID id;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Column(name = "source_id", nullable = false)
    private String sourceId;

    @Transient
    private boolean isNew = true;

    protected SyncedRow() {
    }

    protected SyncedRow(UUID accountId, String sourceId) {
        this.id = UUID.randomUUID();
        this.accountId = accountId;
        this.sourceId = sourceId;
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    @PostLoad
    @PostPersist
    void stored() {
        isNew = false;
    }

    public UUID getAccountId() {
        return accountId;
    }

    public String getSourceId() {
        return sourceId;
    }
}
