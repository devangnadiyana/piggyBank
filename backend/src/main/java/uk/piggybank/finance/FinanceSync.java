package uk.piggybank.finance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** How the last read of a person's money page went: when, from where, and what was wrong if it failed. */
@Entity
@Table(name = "finance_syncs")
public class FinanceSync {

    @Id
    @Column(name = "account_id")
    private UUID accountId;

    @Column(nullable = false)
    private String source;

    /** When the money page was last read successfully. Null if it never has been. */
    @Column(name = "synced_at")
    private Instant syncedAt;

    @Column(name = "rows_read", nullable = false)
    private int rowsRead;

    /** Rows that were left out and why, one per line. */
    @Column(nullable = false)
    private String warnings = "";

    /** Why the last attempt failed. Null when it worked. */
    private String problem;

    protected FinanceSync() {
    }

    public FinanceSync(UUID accountId, String source) {
        this.accountId = accountId;
        this.source = source;
    }

    public void succeeded(String source, Instant at, int rowsRead, List<String> warnings) {
        this.source = source;
        this.syncedAt = at;
        this.rowsRead = rowsRead;
        this.warnings = String.join("\n", warnings);
        this.problem = null;
    }

    /** The last good copy is kept, so the outlook still works from it. */
    public void failed(String source, String problem) {
        this.source = source;
        this.problem = problem.length() > 500 ? problem.substring(0, 500) : problem;
    }

    public UUID getAccountId() {
        return accountId;
    }

    public String getSource() {
        return source;
    }

    public Instant getSyncedAt() {
        return syncedAt;
    }

    public int getRowsRead() {
        return rowsRead;
    }

    public List<String> getWarnings() {
        return warnings.isEmpty() ? List.of() : List.of(warnings.split("\n"));
    }

    public String getProblem() {
        return problem;
    }
}
