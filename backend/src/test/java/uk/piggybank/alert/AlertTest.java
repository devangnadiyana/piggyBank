package uk.piggybank.alert;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AlertTest {

    @Test
    void textLongerThanItsColumnIsCutWithAnEllipsis() {
        String longName = "x".repeat(200);

        Alert alert = new Alert(UUID.randomUUID(), null, AlertKind.PRICE_DROP, longName, "body", Instant.now());

        assertThat(alert.getTitle()).hasSize(Alert.TITLE_LIMIT).endsWith("...");
        assertThat(alert.getBody()).isEqualTo("body");
    }

    @Test
    void aNewAlertIsWaitingToBeSent() {
        Alert alert = new Alert(UUID.randomUUID(), null, AlertKind.BRIEFING, "t", "b", Instant.now());

        assertThat(alert.getSentAt()).isNull();
        assertThat(alert.getAttempts()).isZero();
        alert.recordFailedAttempt();
        assertThat(alert.getAttempts()).isEqualTo(1);
    }
}
