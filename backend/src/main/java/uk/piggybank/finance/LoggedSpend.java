package uk.piggybank.finance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import uk.piggybank.money.Money;

import java.time.LocalDate;
import java.util.UUID;

/** One spend the person logged on their money page. A negative amount is a refund. */
@Entity
@Table(name = "finance_spends")
public class LoggedSpend extends SyncedRow {

    @Column(nullable = false)
    private String description;

    @Column(name = "amount_pence", nullable = false)
    private Money amount;

    @Column(name = "spent_on", nullable = false)
    private LocalDate spentOn;

    @Column(nullable = false)
    private String category;

    protected LoggedSpend() {
    }

    public LoggedSpend(UUID accountId, FinanceSnapshot.SpendRow row) {
        super(accountId, row.sourceId());
        this.description = row.description();
        this.amount = row.amount();
        this.spentOn = row.spentOn();
        this.category = row.category();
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

    public String getCategory() {
        return category;
    }
}
