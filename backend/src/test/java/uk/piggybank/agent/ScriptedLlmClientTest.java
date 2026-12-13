package uk.piggybank.agent;

import org.junit.jupiter.api.Test;
import uk.piggybank.ai.Block;
import uk.piggybank.ai.LlmMessage;
import uk.piggybank.ai.LlmReply;
import uk.piggybank.ai.ToolDefinition;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ScriptedLlmClientTest {

    private static final List<ToolDefinition> TOOLS = List.of(
            new ToolDefinition("get_spending_summary", "", ToolDefinition.noInputs()),
            new ToolDefinition("cheapest_bus_ticket", "", ToolDefinition.noInputs()),
            new ToolDefinition("get_watchlist_deals", "", ToolDefinition.noInputs()));

    private final ScriptedLlmClient model = new ScriptedLlmClient();

    @Test
    void itPicksTheToolThatMatchesTheQuestion() {
        assertThat(ScriptedLlmClient.pickTool("how much have i spent this week?")).isEqualTo("get_spending_summary");
        assertThat(ScriptedLlmClient.pickTool("which bus ticket should i buy")).isEqualTo("cheapest_bus_ticket");
        assertThat(ScriptedLlmClient.pickTool("any deals today?")).isEqualTo("get_watchlist_deals");
        assertThat(ScriptedLlmClient.pickTool("tell me a joke")).isNull();
    }

    @Test
    void likeTheRealModelItAsksForTheToolFirstAndAnswersWithItsResult() {
        LlmReply first = model.reply("", List.of(LlmMessage.user("What's my budget?")), TOOLS, 100);
        assertThat(first.toolUses()).singleElement().satisfies(use -> assertThat(use.name()).isEqualTo("get_spending_summary"));

        LlmReply second = model.reply("", List.of(
                LlmMessage.user("What's my budget?"),
                new LlmMessage(LlmMessage.Role.ASSISTANT, first.blocks()),
                new LlmMessage(LlmMessage.Role.USER, List.of(new Block.ToolResult(first.toolUses().getFirst().id(), "£10 left", false)))),
                TOOLS, 100);
        assertThat(second.wantsTools()).isFalse();
        assertThat(second.text()).contains("£10 left");
    }

    @Test
    void anythingElseGetsTheOfflineExplanation() {
        assertThat(model.reply("", List.of(LlmMessage.user("Write me a poem")), TOOLS, 100).text())
                .isEqualTo(ScriptedLlmClient.OFFLINE_HELP);
        // A tool that was not offered is never asked for.
        assertThat(model.reply("", List.of(LlmMessage.user("my budget")), List.of(), 100).wantsTools()).isFalse();
    }
}
