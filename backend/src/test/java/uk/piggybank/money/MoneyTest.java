package uk.piggybank.money;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MoneyTest {

    @Test
    void readsTheWaysPeopleWriteAmounts() {
        assertThat(Money.parse("1.25").pence()).isEqualTo(125);
        assertThat(Money.parse("£1.25").pence()).isEqualTo(125);
        assertThat(Money.parse(" 3 ").pence()).isEqualTo(300);
        assertThat(Money.parse("1,234.50").pence()).isEqualTo(123450);
        assertThat(Money.parse("-0.50").pence()).isEqualTo(-50);
        assertThat(Money.parse("1.5").pence()).isEqualTo(150);
        assertThat(Money.parse("1.230").pence()).isEqualTo(123);   // a trailing zero is not a fraction of a penny
    }

    @Test
    void refusesFractionsOfAPennyAndNonsense() {
        assertThatThrownBy(() -> Money.parse("1.234")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("two decimal places");
        assertThatThrownBy(() -> Money.parse("cheap")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Money.parse("")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Money.parse(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void addsUpExactlyWhereDoublesWouldNot() {
        // 0.10 + 0.20 in doubles is 0.30000000000000004.
        assertThat(Money.parse("0.10").plus(Money.parse("0.20"))).isEqualTo(Money.parse("0.30"));
        assertThat(Money.sum(List.of(Money.ofPence(145), Money.ofPence(-20), Money.ofPence(250)))).isEqualTo(Money.ofPence(375));
        assertThat(Money.sum(List.of())).isEqualTo(Money.ZERO);
    }

    @Test
    void roundsHalfPenniesToTheEvenPenny() {
        assertThat(Money.ofPence(125).times(new BigDecimal("0.1"))).isEqualTo(Money.ofPence(12));   // 12.5 -> 12
        assertThat(Money.ofPence(175).times(new BigDecimal("0.1"))).isEqualTo(Money.ofPence(18));   // 17.5 -> 18
        assertThat(Money.ofPence(100).times(new BigDecimal("0.333"))).isEqualTo(Money.ofPence(33));
    }

    @Test
    void dividesDownSoTheDailyAllowanceNeverOverspends() {
        assertThat(Money.ofPence(1000).dividedBy(3)).isEqualTo(Money.ofPence(333));
        assertThatThrownBy(() -> Money.ofPence(1000).dividedBy(0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void printsForPeopleAndForJson() {
        assertThat(Money.ofPence(125)).hasToString("£1.25");
        assertThat(Money.ofPence(-50)).hasToString("-£0.50");
        assertThat(Money.ofPence(5).toPlainString()).isEqualTo("0.05");
        assertThat(Money.ofPence(-1999).toPlainString()).isEqualTo("-19.99");
    }

    @Test
    void comparesByAmount() {
        assertThat(Money.ofPence(99).isLessThan(Money.ofPence(100))).isTrue();
        assertThat(Money.ofPence(100).isGreaterThan(Money.ofPence(99))).isTrue();
        assertThat(Money.min(Money.ofPence(5), Money.ofPence(3))).isEqualTo(Money.ofPence(3));
        assertThat(Money.max(Money.ofPence(5), Money.ofPence(3))).isEqualTo(Money.ofPence(5));
        assertThat(Money.ofPence(-1).isNegative()).isTrue();
        assertThat(Money.ZERO.isZero()).isTrue();
    }

    @Test
    void overflowFailsLoudlyInsteadOfWrappingRound() {
        assertThatThrownBy(() -> Money.ofPence(Long.MAX_VALUE).plus(Money.ofPence(1))).isInstanceOf(ArithmeticException.class);
    }

    @Test
    void poundsWithFractionsOfAPennyRoundToTheNearestPennyAndExactHalvesToTheEvenOne() {
        assertThat(Money.ofPounds(new BigDecimal("412.6"))).isEqualTo(Money.parse("412.60"));
        assertThat(Money.ofPounds(new BigDecimal("12.346"))).isEqualTo(Money.parse("12.35"));
        assertThat(Money.ofPounds(new BigDecimal("12.345"))).isEqualTo(Money.parse("12.34"));
        assertThat(Money.ofPounds(new BigDecimal("12.355"))).isEqualTo(Money.parse("12.36"));
        assertThat(Money.ofPounds(new BigDecimal("-5"))).isEqualTo(Money.parse("-5.00"));
    }

    @Test
    void inJsonAnAmountIsAStringOfPounds() {
        assertThat(JsonMapper.shared().writeValueAsString(Money.parse("1.25"))).isEqualTo("\"1.25\"");
        assertThat(JsonMapper.shared().writeValueAsString(Money.parse("-0.50"))).isEqualTo("\"-0.50\"");
    }
}
