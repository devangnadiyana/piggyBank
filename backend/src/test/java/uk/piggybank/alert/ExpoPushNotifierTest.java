package uk.piggybank.alert;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import uk.piggybank.support.PretendServer;

import java.io.IOException;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ExpoPushNotifierTest {

    private PretendServer expo;

    @BeforeEach
    void start() throws IOException {
        expo = new PretendServer();
    }

    @AfterEach
    void stop() {
        expo.close();
    }

    @Test
    void itSendsOneMessagePerPhoneAndHandsBackPhonesThatHaveGone() {
        expo.willAnswer(200, "application/json", """
                {"data":[{"status":"ok","id":"a"},
                         {"status":"error","message":"gone","details":{"error":"DeviceNotRegistered"}}]}""");
        ExpoPushNotifier push = new ExpoPushNotifier(RestClient.create(), expo.url(), "");

        PushNotifier.PushResult result = push.send(List.of("ExponentPushToken[aaa]", "ExponentPushToken[bbb]"),
                "Milk is £1.10 at Tesco", "21% below its usual £1.40.");

        assertThat(result.delivered()).isEqualTo(1);
        assertThat(result.deadTokens()).containsExactly("ExponentPushToken[bbb]");
        assertThat(expo.path()).isEqualTo("/--/api/v2/push/send");
        assertThat(expo.header("Authorization")).isNull();
        assertThat(expo.bodyAsText())
                .contains("\"to\":\"ExponentPushToken[aaa]\"")
                .contains("\"to\":\"ExponentPushToken[bbb]\"")
                .contains("\"title\":\"Milk is £1.10 at Tesco\"");
    }

    @Test
    void anAccessTokenIsSentWhenOneIsSet() {
        expo.willAnswer(200, "application/json", "{\"data\":[{\"status\":\"ok\"}]}");

        new ExpoPushNotifier(RestClient.create(), expo.url(), "secret").send(List.of("ExponentPushToken[aaa]"), "t", "b");

        assertThat(expo.header("Authorization")).isEqualTo("Bearer secret");
    }

    @Test
    void moreThanAHundredPhonesAreSentInBatches() {
        expo.willAnswer(200, "application/json", "{\"data\":[]}");
        List<String> tokens = IntStream.range(0, 150).mapToObj(i -> "ExponentPushToken[" + i + "]").toList();

        new ExpoPushNotifier(RestClient.create(), expo.url(), "").send(tokens, "t", "b");

        assertThat(expo.calls()).isEqualTo(2);
    }

    @Test
    void anHttpErrorIsThrownSoTheAlertIsRetriedLater() {
        expo.willAnswer(503, "text/plain", "down");

        assertThatThrownBy(() -> new ExpoPushNotifier(RestClient.create(), expo.url(), "")
                .send(List.of("ExponentPushToken[aaa]"), "t", "b"))
                .isInstanceOf(RestClientException.class);
    }
}
