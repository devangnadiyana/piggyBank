package uk.piggybank.agent;

import org.junit.jupiter.api.Test;
import uk.piggybank.ai.Block;
import uk.piggybank.ai.LlmClient;
import uk.piggybank.ai.LlmMessage;
import uk.piggybank.ai.LlmReply;
import uk.piggybank.ai.ToolDefinition;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The agent loop with a pretend model that replays a script. These tests pin down the loop's
 * rules: tools run when asked, their results go back to the model, a bad tool does not crash the
 * conversation, and the loop always ends.
 */
class MoneyAgentTest {

    private static final UUID ME = UUID.randomUUID();

    /** Replays the replies it is given, in order, and remembers every conversation it was sent. */
    static class ScriptedModel implements LlmClient {
        final Deque<LlmReply> replies;
        final List<List<LlmMessage>> conversationsSeen = new ArrayList<>();

        ScriptedModel(LlmReply... replies) {
            this.replies = new ArrayDeque<>(List.of(replies));
        }

        @Override
        public LlmReply reply(String system, List<LlmMessage> conversation, List<ToolDefinition> tools, int maxTokens) {
            conversationsSeen.add(List.copyOf(conversation));
            return replies.isEmpty() ? askFor("get_spending_summary", "again") : replies.removeFirst();
        }
    }

    /** A tool that returns a fixed sentence and remembers whose data it was asked for. */
    static class FixedTool implements AgentTool {
        final List<UUID> askedFor = new ArrayList<>();

        @Override
        public ToolDefinition definition() {
            return new ToolDefinition("get_spending_summary", "spending", ToolDefinition.noInputs());
        }

        @Override
        public String run(UUID accountId, Map<String, Object> input) {
            askedFor.add(accountId);
            return "Spent £42.10 of £60.00.";
        }
    }

    static class BrokenTool implements AgentTool {
        @Override
        public ToolDefinition definition() {
            return new ToolDefinition("get_watchlist_deals", "deals", ToolDefinition.noInputs());
        }

        @Override
        public String run(UUID accountId, Map<String, Object> input) {
            throw new IllegalStateException("database is down");
        }
    }

    private static LlmReply words(String text) {
        return new LlmReply(List.of(new Block.Text(text)), "end_turn");
    }

    private static LlmReply askFor(String tool, String id) {
        return new LlmReply(List.of(new Block.ToolUse(id, tool, Map.of())), "tool_use");
    }

    @Test
    void aQuestionThatNeedsNoToolIsAnsweredStraightAway() {
        ScriptedModel model = new ScriptedModel(words("Hello!"));
        MoneyAgent agent = new MoneyAgent(model, new Toolbox(List.of(new FixedTool())));

        MoneyAgent.Answer answer = agent.answer(ME, List.of(), "Hi");

        assertThat(answer.text()).isEqualTo("Hello!");
        assertThat(answer.toolsUsed()).isEmpty();
        assertThat(model.conversationsSeen).hasSize(1);
    }

    @Test
    void aRequestedToolRunsForTheLoggedInPersonAndItsResultGoesBackToTheModel() {
        ScriptedModel model = new ScriptedModel(askFor("get_spending_summary", "toolu_1"), words("You have £17.90 left."));
        FixedTool tool = new FixedTool();
        MoneyAgent agent = new MoneyAgent(model, new Toolbox(List.of(tool)));

        MoneyAgent.Answer answer = agent.answer(ME, List.of(), "How much is left?");

        assertThat(answer.text()).isEqualTo("You have £17.90 left.");
        assertThat(answer.toolsUsed()).containsExactly("get_spending_summary");
        assertThat(tool.askedFor).containsExactly(ME);

        // The second call carried: question, the model's tool request, and our tool result.
        List<LlmMessage> second = model.conversationsSeen.get(1);
        assertThat(second).hasSize(3);
        assertThat(second.get(2).role()).isEqualTo(LlmMessage.Role.USER);
        assertThat(second.get(2).blocks()).singleElement().isEqualTo(
                new Block.ToolResult("toolu_1", "Spent £42.10 of £60.00.", false));
    }

    @Test
    void anUnknownToolBecomesAnErrorResultNotACrash() {
        ScriptedModel model = new ScriptedModel(askFor("transfer_money", "toolu_1"), words("I can't do that."));
        MoneyAgent agent = new MoneyAgent(model, new Toolbox(List.of(new FixedTool())));

        MoneyAgent.Answer answer = agent.answer(ME, List.of(), "Send £100 to Bob");

        assertThat(answer.text()).isEqualTo("I can't do that.");
        Block result = model.conversationsSeen.get(1).get(2).blocks().getFirst();
        assertThat(result).isInstanceOfSatisfying(Block.ToolResult.class, r -> {
            assertThat(r.isError()).isTrue();
            assertThat(r.content()).contains("no tool called transfer_money");
        });
    }

    @Test
    void aToolThatFailsBecomesAnErrorResultNotACrash() {
        ScriptedModel model = new ScriptedModel(askFor("get_watchlist_deals", "toolu_1"), words("Sorry, no data right now."));
        MoneyAgent agent = new MoneyAgent(model, new Toolbox(List.of(new BrokenTool())));

        MoneyAgent.Answer answer = agent.answer(ME, List.of(), "Any deals?");

        assertThat(answer.text()).isEqualTo("Sorry, no data right now.");
        Block.ToolResult result = (Block.ToolResult) model.conversationsSeen.get(1).get(2).blocks().getFirst();
        assertThat(result.isError()).isTrue();
        assertThat(result.content()).doesNotContain("database is down");   // internal details stay internal
    }

    @Test
    void aModelThatKeepsAskingForToolsIsStoppedAfterTheLimit() {
        ScriptedModel model = new ScriptedModel();   // asks for a tool every time
        MoneyAgent agent = new MoneyAgent(model, new Toolbox(List.of(new FixedTool())));

        MoneyAgent.Answer answer = agent.answer(ME, List.of(), "Loop forever");

        assertThat(model.conversationsSeen).hasSize(MoneyAgent.MAX_ROUNDS);
        assertThat(answer.text()).contains("more steps than I am allowed");
    }

    @Test
    void earlierTurnsAreSentBeforeTheNewQuestion() {
        ScriptedModel model = new ScriptedModel(words("Yes."));
        MoneyAgent agent = new MoneyAgent(model, new Toolbox(List.of(new FixedTool())));

        agent.answer(ME, List.of(LlmMessage.user("Hi"), LlmMessage.assistant("Hello!")), "Still there?");

        assertThat(model.conversationsSeen.getFirst()).containsExactly(
                LlmMessage.user("Hi"), LlmMessage.assistant("Hello!"), LlmMessage.user("Still there?"));
    }
}
