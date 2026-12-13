package uk.piggybank.price;

import org.junit.jupiter.api.Test;
import uk.piggybank.money.Money;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The deal detector's rules, one test each. The detector is plain arithmetic, so these run in
 * milliseconds and need no database.
 */
class DealDetectorTest {

    // The app's defaults: 90 days of history, at least 3 earlier prices, 10% below usual.
    private final DealDetector detector = new DealDetector(Duration.ofDays(90), 3, new BigDecimal("0.10"));

    private static List<Money> pence(long... values) {
        return Arrays.stream(values).mapToObj(Money::ofPence).toList();
    }

    @Test
    void withTooLittleHistoryItDoesNotGuess() {
        DealVerdict verdict = detector.judge(Money.ofPence(100), null, pence(140, 140));

        assertThat(verdict.kind()).isEqualTo(DealVerdict.Kind.NOT_ENOUGH_HISTORY);
        assertThat(verdict.usualPrice()).isNull();
        assertThat(verdict.describe()).contains("not enough price history");
    }

    @Test
    void aPriceWellBelowUsualIsAGenuineDrop() {
        DealVerdict verdict = detector.judge(Money.ofPence(112), null, pence(140, 145, 140));

        assertThat(verdict.kind()).isEqualTo(DealVerdict.Kind.GENUINE_DROP);
        assertThat(verdict.usualPrice()).isEqualTo(Money.ofPence(140));
        assertThat(verdict.percentBelowUsual()).isEqualByComparingTo(new BigDecimal("20.0"));
        assertThat(verdict.savingAgainstUsual()).isEqualTo(Money.ofPence(28));
        assertThat(verdict.describe()).isEqualTo("£1.12, 20% below its usual £1.40.");
    }

    @Test
    void exactlyTenPercentBelowCounts() {
        assertThat(detector.judge(Money.ofPence(90), null, pence(100, 100, 100)).kind())
                .isEqualTo(DealVerdict.Kind.GENUINE_DROP);
    }

    @Test
    void aSmallDipIsJustTheUsualPrice() {
        assertThat(detector.judge(Money.ofPence(91), null, pence(100, 100, 100)).kind())
                .isEqualTo(DealVerdict.Kind.USUAL_PRICE);
        assertThat(detector.judge(Money.ofPence(100), null, pence(100, 100, 100)).kind())
                .isEqualTo(DealVerdict.Kind.USUAL_PRICE);
    }

    @Test
    void anythingAboveUsualIsARise() {
        DealVerdict verdict = detector.judge(Money.ofPence(150), null, pence(140, 140, 140));

        assertThat(verdict.kind()).isEqualTo(DealVerdict.Kind.PRICE_RISE);
        assertThat(verdict.percentBelowUsual()).isNegative();
    }

    @Test
    void aWasPriceHigherThanAnythingSeenRecentlyIsFlaggedAsInflated() {
        // Shelf label: "was £2.00, now £1.40". It has never been £2.00 in the last 90 days.
        DealVerdict verdict = detector.judge(Money.ofPence(140), Money.ofPence(200), pence(140, 145, 140));

        assertThat(verdict.wasPriceInflated()).isTrue();
        assertThat(verdict.isGenuineDrop()).isFalse();
        assertThat(verdict.describe()).contains("saving it claims is inflated");
    }

    @Test
    void anHonestWasPriceIsNotFlagged() {
        DealVerdict verdict = detector.judge(Money.ofPence(120), Money.ofPence(150), pence(150, 150, 150));

        assertThat(verdict.wasPriceInflated()).isFalse();
        assertThat(verdict.isGenuineDrop()).isTrue();
    }

    @Test
    void oneMisreadPriceInTheHistoryDoesNotFakeADeal() {
        // A receipt misread as £14.50 should not make £1.45 look like a 90% drop.
        assertThat(detector.judge(Money.ofPence(145), null, pence(145, 1450, 140, 150)).kind())
                .isEqualTo(DealVerdict.Kind.USUAL_PRICE);
    }

    @Test
    void settingsThatMakeNoSenseAreRefusedAtStartUp() {
        assertThatThrownBy(() -> new DealDetector(Duration.ofDays(90), 0, new BigDecimal("0.10")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DealDetector(Duration.ofDays(90), 3, new BigDecimal("1.5")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
