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
    void moneyQuestionsAboutTheFutureGoToTheOutlookTools() {
        assertThat(ScriptedLlmClient.pickTool("how long will my money last?")).isEqualTo("get_money_outlook");
        assertThat(ScriptedLlmClient.pickTool("am i on track for my goals?")).isEqualTo("get_money_outlook");
        assertThat(ScriptedLlmClient.pickTool("can i afford a holiday?")).isEqualTo("get_money_outlook");
        assertThat(ScriptedLlmClient.pickTool("how can i cut back?")).isEqualTo("get_ways_to_cut_back");
        assertThat(ScriptedLlmClient.pickTool("how long would £500 last?")).isEqualTo("time_to_spend");
        assertThat(ScriptedLlmClient.pickTool("can i afford £120 trainers?")).isEqualTo("what_if");
        assertThat(ScriptedLlmClient.pickTool("what if i cut eating out by 50%?")).isEqualTo("what_if");
    }

    @Test
    void itReadsTheAmountOrTheCutFromTheQuestionLikeAModelWould() {
        assertThat(ScriptedLlmClient.inputs("time_to_spend", "how long would £1,200 last?")).containsEntry("amount", "1,200");
        assertThat(ScriptedLlmClient.inputs("what_if", "can i afford £120.50 trainers?")).containsEntry("one_off_amount", "120.50");
        assertThat(ScriptedLlmClient.inputs("what_if", "what if i cut eating out by 50%?"))
                .containsEntry("cut_category", "eating out")
                .containsEntry("cut_percent", 50);
        assertThat(ScriptedLlmClient.inputs("get_money_outlook", "how long will my money last?")).isEmpty();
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
