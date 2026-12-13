package uk.piggybank.agent;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import uk.piggybank.briefing.BriefingJob;
import uk.piggybank.support.Api;
import uk.piggybank.support.IntegrationTest;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The agent and the briefing on the running app. Offline, the agent is ScriptedLlmClient, so
 * these tests check the plumbing (the loop, the tools, the person's own data, conversations)
 * rather than a model's wording.
 */
class AgentAndBriefingApiTest extends IntegrationTest {

    @Autowired
    BriefingJob briefingJob;

    @Test
    void theAgentAnswersFromThePersonsOwnSpendingThroughTheSpendingTool() {
        Api person = newPerson();
        person.put("/api/me/budget", Map.of("weeklyFoodBudget", "50.00"));
        person.post("/api/expenses", Map.of("category", "FOOD", "description", "Lunch", "amount", "8.00"));

        Api.Reply reply = person.post("/api/agent/chat", Map.of("message", "How much budget have I got left?"));

        assertThat(reply.status()).isEqualTo(200);
        assertThat(reply.get("toolsUsed")).isEqualTo(List.of("get_spending_summary"));
        assertThat(reply.string("reply")).contains("£8.00 spent on food of the £50.00 budget, £42.00 left");
        assertThat(reply.string("conversationId")).isNotBlank();
    }

    @Test
    void aConversationCanBeContinued() {
        Api person = newPerson();
        String conversation = person.post("/api/agent/chat", Map.of("message", "Any deals?")).string("conversationId");

        Api.Reply next = person.post("/api/agent/chat", Map.of("message", "And my bus tickets?", "conversationId", conversation));

        assertThat(next.status()).isEqualTo(200);
        assertThat(next.string("conversationId")).isEqualTo(conversation);
        assertThat(next.string("reply")).contains("No bus fares entered yet");
    }

    @Test
    void anEmptyQuestionIsRefused() {
        assertThat(newPerson().post("/api/agent/chat", Map.of("message", "  ")).status()).isEqualTo(400);
    }

    @Test
    void theBriefingIsBuiltFromTheWeeksFigures() {
        Api person = newPerson();
        person.put("/api/me/budget", Map.of("weeklyFoodBudget", "40.00"));

        Api.Reply briefing = person.get("/api/briefing");

        assertThat(briefing.status()).isEqualTo(200);
        assertThat(briefing.string("text")).startsWith("Week of").contains("£0.00 spent on food of the £40.00 budget");
    }

    @Test
    void theMorningJobSavesABriefingForEveryoneWhoWantsOne() {
        Api wantsIt = newPerson();
        Api doesNot = newPerson();
        doesNot.put("/api/me/briefing", Map.of("enabled", false));

        assertThat(briefingJob.sendAll()).isPositive();

        assertThat(wantsIt.getList("/api/alerts").list())
                .anySatisfy(alert -> assertThat(alert.get("kind")).isEqualTo("BRIEFING"));
        assertThat(doesNot.getList("/api/alerts").list()).isEmpty();
    }
}
