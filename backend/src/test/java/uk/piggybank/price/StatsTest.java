package uk.piggybank.price;

import org.junit.jupiter.api.Test;
import uk.piggybank.money.Money;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StatsTest {

    private static List<Money> pence(long... values) {
        return Arrays.stream(values).mapToObj(Money::ofPence).toList();
    }

    @Test
    void theMedianIsTheMiddlePrice() {
        assertThat(Stats.median(pence(150, 100, 140))).isEqualTo(Money.ofPence(140));
    }

    @Test
    void withAnEvenCountTheMedianAveragesTheTwoMiddlePricesRoundingHalfToEven() {
        assertThat(Stats.median(pence(100, 120, 140, 160))).isEqualTo(Money.ofPence(130));
        assertThat(Stats.median(pence(100, 101))).isEqualTo(Money.ofPence(100));   // 100.5 -> 100
        assertThat(Stats.median(pence(101, 102))).isEqualTo(Money.ofPence(102));   // 101.5 -> 102
    }

    @Test
    void oneStrangePriceBarelyMovesTheMedian() {
        // A misread £14.50 would drag an average to £3.98; the median stays at £1.45.
        assertThat(Stats.median(pence(145, 145, 140, 1450, 150))).isEqualTo(Money.ofPence(145));
    }

    @Test
    void percentBelowIsRoundedToOneDecimalPlace() {
        assertThat(Stats.percentBelow(Money.ofPence(140), Money.ofPence(112))).isEqualByComparingTo(new BigDecimal("20.0"));
        assertThat(Stats.percentBelow(Money.ofPence(300), Money.ofPence(200))).isEqualByComparingTo(new BigDecimal("33.3"));
        assertThat(Stats.percentBelow(Money.ofPence(100), Money.ofPence(110))).isEqualByComparingTo(new BigDecimal("-10.0"));
    }

    @Test
    void emptyListsAndZeroReferencesAreRefused() {
        assertThatThrownBy(() -> Stats.median(List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Stats.percentBelow(Money.ZERO, Money.ofPence(1))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void highestAndLowest() {
        assertThat(Stats.highest(pence(3, 9, 1))).isEqualTo(Money.ofPence(9));
        assertThat(Stats.lowest(pence(3, 9, 1))).isEqualTo(Money.ofPence(1));
    }
}
