package uk.piggybank.outlook;

import uk.piggybank.finance.FinanceSnapshot;
import uk.piggybank.money.Money;
import uk.piggybank.spending.LedgerEntry;

import java.time.LocalDate;
import java.util.List;

/**
 * Everything the outlook is worked out from. Plain values, so the calculation can be tested with
 * any day and any money picture.
 *
 * @param spends the last eight weeks of spending, each spend counted once
 * @param buffer the cushion never to plan to spend, such as £50
 */
public record OutlookInputs(LocalDate today,
                            List<FinanceSnapshot.AccountRow> accounts,
                            List<LedgerEntry> spends,
                            List<FinanceSnapshot.RegularRow> regulars,
                            List<FinanceSnapshot.GoalRow> goals,
                            Money buffer) {
}
