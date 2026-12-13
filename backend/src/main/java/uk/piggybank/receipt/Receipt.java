package uk.piggybank.receipt;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import uk.piggybank.money.Money;
import uk.piggybank.price.Store;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * One shop, as it was saved from a receipt photo.
 *
 * The lines belong to the receipt: they are saved and deleted with it (cascade), and a line
 * removed from the list is deleted from the table (orphanRemoval).
 */
@Entity
@Table(name = "receipts")
public class Receipt {

    @Id
    private UUID id;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Store store;

    /** The name as printed, kept because OTHER alone would lose it. */
    @Column(name = "store_name", nullable = false)
    private String storeName;

    @Column(name = "purchased_on", nullable = false)
    private LocalDate purchasedOn;

    @Column(name = "total_pence", nullable = false)
    private Money total;

    /** False when the lines do not add up to the printed total: a hint that something was misread. */
    @Column(name = "lines_match_total", nullable = false)
    private boolean linesMatchTotal;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "receipt", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("lineNumber")
    private List<ReceiptLine> lines = new ArrayList<>();

    protected Receipt() {
    }

    public Receipt(UUID accountId, Store store, String storeName, LocalDate purchasedOn, Money total,
                   boolean linesMatchTotal, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.accountId = accountId;
        this.store = store;
        this.storeName = storeName;
        this.purchasedOn = purchasedOn;
        this.total = total;
        this.linesMatchTotal = linesMatchTotal;
        this.createdAt = createdAt;
    }

    public void addLine(ReceiptLine line) {
        line.belongTo(this);
        lines.add(line);
    }

    public UUID getId() {
        return id;
    }

    public UUID getAccountId() {
        return accountId;
    }

    public Store getStore() {
        return store;
    }

    public String getStoreName() {
        return storeName;
    }

    public LocalDate getPurchasedOn() {
        return purchasedOn;
    }

    public Money getTotal() {
        return total;
    }

    public boolean isLinesMatchTotal() {
        return linesMatchTotal;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public List<ReceiptLine> getLines() {
        return lines;
    }
}
