package uk.piggybank.receipt;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import uk.piggybank.money.Money;

import java.util.UUID;

/** One line of a receipt. Discounts are lines too, with a negative total. */
@Entity
@Table(name = "receipt_lines")
public class ReceiptLine {

    @Id
    private UUID id;

    /** LAZY: loading a line does not load its whole receipt unless something asks for it. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "receipt_id", nullable = false)
    private Receipt receipt;

    @Column(name = "line_number", nullable = false)
    private int lineNumber;

    @Column(nullable = false)
    private String description;

    /** The product this line was matched to; null for discounts, bags and anything unmatched. */
    @Column(name = "product_id")
    private UUID productId;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "unit_price_pence", nullable = false)
    private Money unitPrice;

    @Column(name = "line_total_pence", nullable = false)
    private Money lineTotal;

    protected ReceiptLine() {
    }

    public ReceiptLine(int lineNumber, String description, UUID productId, int quantity, Money unitPrice, Money lineTotal) {
        this.id = UUID.randomUUID();
        this.lineNumber = lineNumber;
        this.description = description;
        this.productId = productId;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.lineTotal = lineTotal;
    }

    void belongTo(Receipt receipt) {
        this.receipt = receipt;
    }

    public int getLineNumber() {
        return lineNumber;
    }

    public String getDescription() {
        return description;
    }

    public UUID getProductId() {
        return productId;
    }

    public int getQuantity() {
        return quantity;
    }

    public Money getUnitPrice() {
        return unitPrice;
    }

    public Money getLineTotal() {
        return lineTotal;
    }
}
