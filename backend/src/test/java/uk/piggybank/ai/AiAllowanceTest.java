package uk.piggybank.ai;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AiAllowanceTest {

    /** A clock the test can move forward by hand. */
    private static Clock movable(AtomicReference<Instant> now) {
        return new Clock() {
            @Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId zone) { return this; }
            @Override public Instant instant() { return now.get(); }
        };
    }

    @Test
    void onceTheDaysAllowanceIsUsedFurtherCallsAreRefusedUntilMidnight() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-12-12T22:00:00Z"));
        AiAllowance allowance = new AiAllowance(2, movable(now));

        allowance.spend();
        allowance.spend();
        assertThatThrownBy(allowance::spend)
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        refused -> assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS));
        assertThat(allowance.usedToday()).isEqualTo(2);

        now.set(Instant.parse("2026-12-13T00:00:01Z"));   // a new day in UTC
        allowance.spend();
        assertThat(allowance.usedToday()).isEqualTo(1);
    }

    @Test
    void zeroMeansNoLimit() {
        AiAllowance allowance = new AiAllowance(0, Clock.systemUTC());
        for (int call = 0; call < 1000; call++) {
            allowance.spend();
        }
        assertThat(allowance.usedToday()).isEqualTo(1000);
    }
}
