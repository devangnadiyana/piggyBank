package uk.piggybank.finance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import uk.piggybank.money.Money;

import java.time.LocalDate;
import java.util.UUID;

/** Something the person is saving towards, as last read from their money page. */
@Entity
@Table(name = "finance_goals")
public class SavingsGoal extends SyncedRow {

    @Column(nullable = false)
    private String name;

    @Column(name = "target_pence", nullable = false)
    private Money target;

    @Column(name = "saved_pence", nullable = false)
    private Money saved;

    /** Null when the goal has no deadline. */
    @Column(name = "due_on")
    private LocalDate dueOn;

    protected SavingsGoal() {
    }

    public SavingsGoal(UUID accountId, FinanceSnapshot.GoalRow row) {
        super(accountId, row.sourceId());
        this.name = row.name();
        this.target = row.target();
        this.saved = row.saved();
        this.dueOn = row.dueOn();
    }

    public FinanceSnapshot.GoalRow toRow() {
        return new FinanceSnapshot.GoalRow(getSourceId(), name, target, saved, dueOn);
    }
}
