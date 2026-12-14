package uk.piggybank.spending;

import org.junit.jupiter.api.Test;
import uk.piggybank.money.Money;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SpendMatcherTest {

    private static final LocalDate MONDAY = LocalDate.of(2026, 12, 14);

    @Test
    void aReceiptAndALoggedSpendOfTheSameAmountADayApartAreTheSameMoney() {
        assertThat(SpendMatcher.alreadyLogged(
                List.of(spend("receipt", MONDAY, "6.24")),
                List.of(spend("logged", MONDAY.plusDays(1), "6.24"))))
                .containsExactly("receipt");
    }

    @Test
    void aPennyOrTwoDaysApartIsADifferentSpend() {
        assertThat(SpendMatcher.alreadyLogged(List.of(spend("receipt", MONDAY, "6.24")),
                List.of(spend("logged", MONDAY, "6.25")))).isEmpty();
        assertThat(SpendMatcher.alreadyLogged(List.of(spend("receipt", MONDAY, "6.24")),
                List.of(spend("logged", MONDAY.plusDays(2), "6.24")))).isEmpty();
    }

    @Test
    void eachLoggedSpendMatchesOneAppSpendAndTheClosestDatesPairFirst() {
        assertThat(SpendMatcher.alreadyLogged(
                List.of(spend("monday", MONDAY, "5.00"), spend("tuesday", MONDAY.plusDays(1), "5.00")),
                List.of(spend("logged", MONDAY.plusDays(1), "5.00"))))
                .containsExactly("tuesday");
    }

    @Test
    void kindsAreReadFromThePersonsOwnCategories() {
        assertThat(SpendKind.of("Groceries")).isEqualTo(SpendKind.FOOD);
        assertThat(SpendKind.of("Eating out")).isEqualTo(SpendKind.FOOD);
        assertThat(SpendKind.of("Coffee")).isEqualTo(SpendKind.FOOD);
        assertThat(SpendKind.of("Bus")).isEqualTo(SpendKind.TRANSPORT);
        assertThat(SpendKind.of("Rent")).isEqualTo(SpendKind.BILLS);
        assertThat(SpendKind.of("Netflix subscription")).isEqualTo(SpendKind.BILLS);
        assertThat(SpendKind.of("Fun")).isEqualTo(SpendKind.OTHER);
        assertThat(SpendKind.of(null)).isEqualTo(SpendKind.OTHER);
    }

    private static SpendMatcher.Spend spend(String key, LocalDate on, String amount) {
        return new SpendMatcher.Spend(key, on, Money.parse(amount));
    }
}
