package uk.piggybank.finance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import uk.piggybank.money.Money;

import java.time.LocalDate;
import java.util.UUID;

/** Pay, rent, a bill or a subscription that repeats, as last read from the person's money page. */
@Entity
@Table(name = "finance_regulars")
public class RegularPayment extends SyncedRow {

    @Column(nullable = false)
    private String name;

    @Column(name = "amount_pence", nullable = false)
    private Money amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Direction direction;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Frequency every;

    @Column(name = "next_on", nullable = false)
    private LocalDate nextOn;

    protected RegularPayment() {
    }

    public RegularPayment(UUID accountId, FinanceSnapshot.RegularRow row) {
        super(accountId, row.sourceId());
        this.name = row.name();
        this.amount = row.amount();
        this.direction = row.direction();
        this.every = row.every();
        this.nextOn = row.nextOn();
    }

    public FinanceSnapshot.RegularRow toRow() {
        return new FinanceSnapshot.RegularRow(getSourceId(), name, amount, direction, every, nextOn);
    }
}
