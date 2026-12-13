package uk.piggybank.account;

import org.junit.jupiter.api.Test;
import uk.piggybank.support.Api;
import uk.piggybank.support.IntegrationTest;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AccountsApiTest extends IntegrationTest {

    private static Map<String, Object> signUp(String email, String password) {
        return Map.of("email", email, "password", password, "displayName", "Devang");
    }

    @Test
    void signUpLogInAndSeeYourOwnAccount() {
        String email = "Devang-" + UUID.randomUUID() + "@Example.com";

        Api.Reply registered = api().post("/api/auth/register", signUp(email, "correct horse battery"));
        assertThat(registered.status()).isEqualTo(201);
        assertThat(registered.string("token")).isNotBlank();

        Api.Reply loggedIn = api().post("/api/auth/login", Map.of("email", email, "password", "correct horse battery"));
        assertThat(loggedIn.status()).isEqualTo(200);

        Api.Reply me = api().withToken(loggedIn.string("token")).get("/api/me");
        assertThat(me.status()).isEqualTo(200);
        assertThat(me.string("email")).isEqualTo(email.toLowerCase());   // emails are stored in lower case
        assertThat(me.json()).doesNotContainKey("passwordHash");
        assertThat(me.get("briefingEnabled")).isEqualTo(true);
    }

    @Test
    void anEmailCanOnlyBeUsedOnceWhateverItsCapitals() {
        String email = "twice-" + UUID.randomUUID() + "@example.com";
        assertThat(api().post("/api/auth/register", signUp(email, "correct horse battery")).status()).isEqualTo(201);

        Api.Reply again = api().post("/api/auth/register", signUp(email.toUpperCase(), "correct horse battery"));

        assertThat(again.status()).isEqualTo(409);
    }

    @Test
    void aWrongPasswordAndAnUnknownEmailGetTheSameAnswer() {
        Api person = newPerson();

        Api.Reply wrongPassword = api().post("/api/auth/login", Map.of("email", person.email(), "password", "wrong password!"));
        Api.Reply unknownEmail = api().post("/api/auth/login", Map.of("email", "nobody-" + UUID.randomUUID() + "@example.com",
                "password", "whatever123"));

        assertThat(wrongPassword.status()).isEqualTo(401);
        assertThat(unknownEmail.status()).isEqualTo(401);
        assertThat(wrongPassword.string("detail")).isEqualTo(unknownEmail.string("detail"));
    }

    @Test
    void aBadSignUpIsRefusedWithReasons() {
        assertThat(api().post("/api/auth/register", signUp("not-an-email", "correct horse battery")).status()).isEqualTo(400);
        assertThat(api().post("/api/auth/register", signUp("short-" + UUID.randomUUID() + "@example.com", "short")).status())
                .isEqualTo(400);
    }

    @Test
    void aForgedTokenIsRefused() {
        assertThat(api().withToken("not.a.real.token").get("/api/me").status()).isEqualTo(401);
    }

    @Test
    void theWeeklyFoodBudgetCanBeSetAndRemoved() {
        Api person = newPerson();

        assertThat(person.put("/api/me/budget", Map.of("weeklyFoodBudget", "60.00")).string("weeklyFoodBudget")).isEqualTo("60.00");

        Map<String, Object> none = new HashMap<>();
        none.put("weeklyFoodBudget", null);
        assertThat(person.put("/api/me/budget", none).get("weeklyFoodBudget")).isNull();

        assertThat(person.put("/api/me/budget", Map.of("weeklyFoodBudget", "-5")).status()).isEqualTo(400);
        assertThat(person.put("/api/me/budget", Map.of("weeklyFoodBudget", "lots")).status()).isEqualTo(400);
    }

    @Test
    void theMorningBriefingCanBeSwitchedOff() {
        Api person = newPerson();

        assertThat(person.put("/api/me/briefing", Map.of("enabled", false)).get("briefingEnabled")).isEqualTo(false);
    }

    @Test
    void aPhoneRegistersForPushNotificationsWithAnExpoToken() {
        Api person = newPerson();

        assertThat(person.post("/api/devices", Map.of("token", "ExponentPushToken[" + UUID.randomUUID() + "]")).status())
                .isEqualTo(204);
        assertThat(person.post("/api/devices", Map.of("token", "not-a-push-token")).status()).isEqualTo(400);
    }
}
