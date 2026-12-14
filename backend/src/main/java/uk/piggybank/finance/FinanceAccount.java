package uk.piggybank.finance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import uk.piggybank.money.Money;

import java.time.Instant;
import java.util.UUID;

/** A bank account, card or cash balance, as last read from the person's money page. */
@Entity
@Table(name = "finance_accounts")
public class FinanceAccount extends SyncedRow {

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private FinanceAccountKind kind;

    /** For a credit card, the amount owed. */
    @Column(name = "balance_pence", nullable = false)
    private Money balance;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected FinanceAccount() {
    }

    public FinanceAccount(UUID accountId, FinanceSnapshot.AccountRow row) {
        super(accountId, row.sourceId());
        this.name = row.name();
        this.kind = row.kind();
        this.balance = row.balance();
        this.updatedAt = row.updatedAt();
    }

    public FinanceSnapshot.AccountRow toRow() {
        return new FinanceSnapshot.AccountRow(getSourceId(), name, kind, balance, updatedAt);
    }
}
