package uk.piggybank.finance;

import org.junit.jupiter.api.Test;
import uk.piggybank.money.Money;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/** What people type in the money page's select columns, and how often payments repeat. */
class ReadingTheMoneyPageWordsTest {

    @Test
    void frequenciesAreReadTheWayPeopleWriteThem() {
        assertThat(Frequency.parse("Month")).isEqualTo(Frequency.MONTH);
        assertThat(Frequency.parse("monthly")).isEqualTo(Frequency.MONTH);
        assertThat(Frequency.parse("every month")).isEqualTo(Frequency.MONTH);
        assertThat(Frequency.parse("Week")).isEqualTo(Frequency.WEEK);
        assertThat(Frequency.parse("2 weeks")).isEqualTo(Frequency.TWO_WEEKS);
        assertThat(Frequency.parse("Fortnightly")).isEqualTo(Frequency.TWO_WEEKS);
        assertThat(Frequency.parse("4 weeks")).isEqualTo(Frequency.FOUR_WEEKS);
        assertThat(Frequency.parse("Quarterly")).isEqualTo(Frequency.QUARTER);
        assertThat(Frequency.parse("Year")).isEqualTo(Frequency.YEAR);
        assertThat(Frequency.parse("annually")).isEqualTo(Frequency.YEAR);
        assertThat(Frequency.parse("sometimes")).isNull();
        assertThat(Frequency.parse("")).isNull();
    }

    @Test
    void aMonthlyPaymentKeepsItsDayInsteadOfDriftingAfterAShortMonth() {
        LocalDate first = LocalDate.of(2027, 1, 31);

        assertThat(Frequency.MONTH.nth(first, 1)).isEqualTo(LocalDate.of(2027, 2, 28));
        assertThat(Frequency.MONTH.nth(first, 2)).isEqualTo(LocalDate.of(2027, 3, 31));
        assertThat(Frequency.MONTH.datesBetween(first, LocalDate.of(2027, 2, 1), LocalDate.of(2027, 4, 30)))
                .containsExactly(LocalDate.of(2027, 2, 28), LocalDate.of(2027, 3, 31), LocalDate.of(2027, 4, 30));
    }

    @Test
    void aPaymentIsSpreadOverAnAverageWeek() {
        assertThat(Frequency.TWO_WEEKS.perWeek(Money.parse("100.00"))).isEqualTo(Money.parse("50.00"));
        assertThat(Frequency.MONTH.perWeek(Money.parse("520.00"))).isEqualTo(Money.parse("120.00"));
        assertThat(Frequency.YEAR.perWeek(Money.parse("1200.00"))).isEqualTo(Money.parse("23.08"));
    }

    @Test
    void accountKindsAndDirectionsAreReadForgivingly() {
        assertThat(FinanceAccountKind.parse("Credit card")).isEqualTo(FinanceAccountKind.CREDIT_CARD);
        assertThat(FinanceAccountKind.parse("Cash ISA")).isEqualTo(FinanceAccountKind.SAVINGS);
        assertThat(FinanceAccountKind.parse("Savings")).isEqualTo(FinanceAccountKind.SAVINGS);
        assertThat(FinanceAccountKind.parse("Cash")).isEqualTo(FinanceAccountKind.CASH);
        assertThat(FinanceAccountKind.parse("Everyday")).isEqualTo(FinanceAccountKind.CURRENT);
        assertThat(FinanceAccountKind.parse(null)).isEqualTo(FinanceAccountKind.CURRENT);

        assertThat(Direction.parse("In")).isEqualTo(Direction.IN);
        assertThat(Direction.parse("Income")).isEqualTo(Direction.IN);
        assertThat(Direction.parse("Out")).isEqualTo(Direction.OUT);
        assertThat(Direction.parse("")).isEqualTo(Direction.OUT);
    }
}
