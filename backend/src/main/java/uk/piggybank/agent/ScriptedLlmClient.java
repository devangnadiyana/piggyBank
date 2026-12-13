package uk.piggybank.agent;

import uk.piggybank.ai.Block;
import uk.piggybank.ai.LlmClient;
import uk.piggybank.ai.LlmMessage;
import uk.piggybank.ai.LlmReply;
import uk.piggybank.ai.ToolDefinition;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * The offline stand-in for the language model: fixed rules instead of a model, so the whole
 * agent loop runs with no key and no cost, and gives the same answer every time.
 *
 * Like the real model, it asks for a tool first and answers once the result comes back:
 *   - a question mentioning budget or spending asks for get_spending_summary;
 *   - buses, tickets or fares ask for cheapest_bus_ticket;
 *   - deals, prices or "cheap" ask for get_watchlist_deals;
 *   - anything else gets a sentence explaining what it can answer offline.
 * When the last message holds tool results, it answers with those results.
 */
public class ScriptedLlmClient implements LlmClient {

    static final String OFFLINE_HELP = "I am running offline, so I can answer questions about your spending, "
            + "your watchlist deals and your bus tickets.";

    @Override
    public LlmReply reply(String system, List<LlmMessage> conversation, List<ToolDefinition> tools, int maxTokens) {
        LlmMessage last = conversation.getLast();

        List<String> results = new ArrayList<>();
        for (Block block : last.blocks()) {
            if (block instanceof Block.ToolResult result) {
                results.add(result.content());
            }
        }
        if (!results.isEmpty()) {
            return words("Here is what I found:\n" + String.join("\n", results));
        }

        String question = last.blocks().stream()
                .filter(Block.Text.class::isInstance)
                .map(block -> ((Block.Text) block).text())
                .findFirst().orElse("")
                .toLowerCase(Locale.ROOT);
        String tool = pickTool(question);
        boolean offered = tools.stream().anyMatch(definition -> definition.name().equals(tool));
        if (tool == null || !offered) {
            return words(OFFLINE_HELP);
        }
        return new LlmReply(List.of(new Block.ToolUse("scripted-" + conversation.size(), tool, Map.of())), "tool_use");
    }

    private static final Pattern SPENDING = Pattern.compile("\\b(budget|spend|spent|spending|left)\\b");
    private static final Pattern BUSES = Pattern.compile("\\b(bus|buses|ticket|tickets|fare|fares|travel)\\b");
    private static final Pattern DEALS = Pattern.compile("\\b(deal|deals|price|prices|cheap|cheaper|offer|offers)\\b");

    static String pickTool(String question) {
        if (SPENDING.matcher(question).find()) {
            return "get_spending_summary";
        }
        if (BUSES.matcher(question).find()) {
            return "cheapest_bus_ticket";
        }
        if (DEALS.matcher(question).find()) {
            return "get_watchlist_deals";
        }
        return null;
    }

    private static LlmReply words(String text) {
        return new LlmReply(List.of(new Block.Text(text)), "end_turn");
    }
}
