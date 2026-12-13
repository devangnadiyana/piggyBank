package uk.piggybank.ai;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import uk.piggybank.support.PretendServer;

import java.io.IOException;
import java.time.Clock;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * AnthropicLlmClient against a pretend Anthropic on this machine: the real class, a real HTTP
 * request and a real JSON reply. Only who answers is pretend. That checks two things no key is
 * needed for: that we send exactly what the API documents, and that we read every kind of reply.
 */
class AnthropicLlmClientTest {

    private static final ToolDefinition SPENDING = new ToolDefinition("get_spending_summary", "This week's spending",
            ToolDefinition.noInputs());

    private PretendServer anthropic;

    @BeforeEach
    void start() throws IOException {
        anthropic = new PretendServer();
    }

    @AfterEach
    void stop() {
        anthropic.close();
    }

    private AnthropicLlmClient client(String key, int callsPerDay) {
        AnthropicMessages api = new AnthropicMessages(RestClient.create(), anthropic.url(), key,
                new AiAllowance(callsPerDay, Clock.systemUTC()));
        return new AnthropicLlmClient(api, "test-model");
    }

    @Test
    void itSendsTheConversationAndToolsTheWayTheApiAsksAndReadsAToolRequestBack() {
        anthropic.willAnswer(200, "application/json", """
                {"type":"message","role":"assistant","stop_reason":"tool_use",
                 "content":[{"type":"text","text":"Let me check."},
                            {"type":"tool_use","id":"toolu_1","name":"get_spending_summary","input":{"week_of":"2026-12-07"}}]}""");

        List<LlmMessage> conversation = List.of(
                LlmMessage.user("How much have I spent?"),
                new LlmMessage(LlmMessage.Role.ASSISTANT, List.of(new Block.ToolUse("toolu_0", "get_spending_summary", Map.of()))),
                new LlmMessage(LlmMessage.Role.USER, List.of(new Block.ToolResult("toolu_0", "Spent £10.00", false))));

        LlmReply reply = client("test-key", 0).reply("Be brief.", conversation, List.of(SPENDING), 800);

        assertThat(reply.stopReason()).isEqualTo("tool_use");
        assertThat(reply.text()).isEqualTo("Let me check.");
        assertThat(reply.toolUses()).singleElement().satisfies(use -> {
            assertThat(use.id()).isEqualTo("toolu_1");
            assertThat(use.name()).isEqualTo("get_spending_summary");
            assertThat(use.input()).containsEntry("week_of", "2026-12-07");
        });

        assertThat(anthropic.method()).isEqualTo("POST");
        assertThat(anthropic.path()).isEqualTo("/v1/messages");
        assertThat(anthropic.header("x-api-key")).isEqualTo("test-key");
        assertThat(anthropic.header("anthropic-version")).isEqualTo("2023-06-01");
        String sent = anthropic.bodyAsText();
        assertThat(sent)
                .contains("\"model\":\"test-model\"")
                .contains("\"max_tokens\":800")
                .contains("\"system\":\"Be brief.\"")
                .contains("\"name\":\"get_spending_summary\"")
                .contains("\"input_schema\"")
                .contains("\"type\":\"tool_use\"")
                .contains("\"type\":\"tool_result\"")
                .contains("\"tool_use_id\":\"toolu_0\"")
                .contains("\"content\":\"Spent £10.00\"")
                .contains("\"thinking\":{\"type\":\"disabled\"}");
    }

    @Test
    void wordsAreFoundEvenWhenAThinkingBlockComesFirst() {
        anthropic.willAnswer(200, "application/json", """
                {"stop_reason":"end_turn","content":[{"type":"thinking","thinking":"","signature":"x"},
                                                     {"type":"text","text":"You have £17.90 left."}]}""");

        LlmReply reply = client("test-key", 0).reply("s", List.of(LlmMessage.user("Hi")), List.of(), 100);

        assertThat(reply.text()).isEqualTo("You have £17.90 left.");
        assertThat(reply.wantsTools()).isFalse();
    }

    @Test
    void withNoToolsTheToolsFieldIsLeftOut() {
        anthropic.willAnswer(200, "application/json", """
                {"stop_reason":"end_turn","content":[{"type":"text","text":"Morning!"}]}""");

        client("test-key", 0).reply("s", List.of(LlmMessage.user("facts")), List.of(), 100);

        assertThat(anthropic.bodyAsText()).doesNotContain("\"tools\"");
    }

    @Test
    void withNoKeyItSaysSoAndCallsNobody() {
        assertThatThrownBy(() -> client("", 0).reply("s", List.of(LlmMessage.user("Hi")), List.of(), 100))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        refused -> assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
        assertThat(anthropic.calls()).isZero();
    }

    @Test
    void anErrorFromAnthropicBecomesA502ThatQuotesIt() {
        anthropic.willAnswer(401, "application/json", """
                {"type":"error","error":{"type":"authentication_error","message":"invalid x-api-key"}}""");

        assertThatThrownBy(() -> client("wrong-key", 0).reply("s", List.of(LlmMessage.user("Hi")), List.of(), 100))
                .isInstanceOfSatisfying(ResponseStatusException.class, refused -> {
                    assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY);
                    assertThat(refused.getReason()).contains("401").contains("invalid x-api-key");
                });
    }

    @Test
    void whenAnthropicCannotBeReachedItIsA502() {
        anthropic.close();

        assertThatThrownBy(() -> client("test-key", 0).reply("s", List.of(LlmMessage.user("Hi")), List.of(), 100))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        refused -> assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY));
    }

    @Test
    void onceTheDaysAllowanceIsUsedNoFurtherCallIsMade() {
        anthropic.willAnswer(200, "application/json", """
                {"stop_reason":"end_turn","content":[{"type":"text","text":"Aye."}]}""");
        AnthropicLlmClient client = client("test-key", 1);

        client.reply("s", List.of(LlmMessage.user("Hi")), List.of(), 100);
        assertThatThrownBy(() -> client.reply("s", List.of(LlmMessage.user("Hi")), List.of(), 100))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        refused -> assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS));
        assertThat(anthropic.calls()).isEqualTo(1);
    }
}
