package uk.piggybank.outlook;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uk.piggybank.finance.FinanceAccount;
import uk.piggybank.finance.FinanceAccountRepository;
import uk.piggybank.finance.RegularPayment;
import uk.piggybank.finance.RegularPaymentRepository;
import uk.piggybank.finance.SavingsGoal;
import uk.piggybank.finance.SavingsGoalRepository;
import uk.piggybank.money.Money;
import uk.piggybank.spending.SpendingLedger;

import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;

/** Gathers a person's money data and hands it to the {@link OutlookCalculator}. */
@Service
public class OutlookService {

    /** Eight weeks of spending: four for the current rate and four before them to compare. */
    private static final int SPENDING_DAYS = 2 * OutlookCalculator.RECENT_DAYS;

    private final FinanceAccountRepository accounts;
    private final RegularPaymentRepository regulars;
    private final SavingsGoalRepository goals;
    private final SpendingLedger ledger;
    private final Money cushion;
    private final Clock clock;
    private final OutlookCalculator calculator = new OutlookCalculator();

    public OutlookService(FinanceAccountRepository accounts, RegularPaymentRepository regulars, SavingsGoalRepository goals,
                          SpendingLedger ledger, @Value("${piggybank.outlook.cushion:50.00}") String cushion, Clock clock) {
        this.accounts = accounts;
        this.regulars = regulars;
        this.goals = goals;
        this.ledger = ledger;
        this.cushion = Money.parse(cushion);
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Outlook outlook(UUID accountId) {
        return calculator.calculate(inputs(accountId));
    }

    @Transactional(readOnly = true)
    public TimeToSpend timeToSpend(UUID accountId, Money amount) {
        return calculator.timeToSpend(inputs(accountId), amount);
    }

    @Transactional(readOnly = true)
    public WhatIf whatIf(UUID accountId, Adjustment change) {
        return calculator.whatIf(inputs(accountId), change);
    }

    /** Read inside the callers' transaction, so all the figures come from the same moment. */
    private OutlookInputs inputs(UUID accountId) {
        LocalDate today = LocalDate.now(clock);
        return new OutlookInputs(today,
                accounts.findByAccountIdOrderByName(accountId).stream().map(FinanceAccount::toRow).toList(),
                ledger.entries(accountId, today.minusDays(SPENDING_DAYS - 1), today),
                regulars.findByAccountIdOrderByName(accountId).stream().map(RegularPayment::toRow).toList(),
                goals.findByAccountIdOrderByName(accountId).stream().map(SavingsGoal::toRow).toList(),
                cushion);
    }
}
