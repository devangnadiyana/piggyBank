package uk.piggybank.agent;

import org.springframework.stereotype.Component;
import uk.piggybank.ai.Block;
import uk.piggybank.ai.LlmClient;
import uk.piggybank.ai.LlmMessage;
import uk.piggybank.ai.LlmReply;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The agent loop: how a language model answers a question using piggyBank's own tools.
 *
 *   1. Send the conversation, plus the list of tools, to the model.
 *   2. If it answers in words, that is the answer.
 *   3. If it asks for tools, run each one, send the results back, and go to 1.
 *
 * The model plans which facts it needs and explains them; the tools, which are tested Java over
 * real data, supply every number. That split is what makes this an agent rather than a chatbot
 * that guesses. MAX_ROUNDS stops a model that keeps asking for tools from looping for ever
 * (and from spending money for ever).
 */
@Component
public class MoneyAgent {

    static final int MAX_ROUNDS = 5;
    static final int MAX_TOKENS = 800;

    static final String SYSTEM = """
            You are piggyBank, a money-saving assistant for one person in the UK.
            Rules:
            - Use the tools for every figure you give: spending, budgets, balances, projections, prices,
              deals and bus fares. Never estimate or invent a number, and never do arithmetic on money
              yourself: ask what_if or time_to_spend instead.
            - For the future (how long money lasts, payday, affording things, goals) use get_money_outlook.
              For saving money or spending less, use get_ways_to_cut_back.
            - Give advice from the heads-ups and numbers the tools return, and be specific: which category,
              how much a week.
            - If a tool says there is no data, say so plainly and say how to add it: log it on the money
              page in Notion, upload a receipt, report a price, watch a product or add a bus fare.
            - Write amounts in pounds, like £1.45.
            - Keep answers short: a few sentences or a short list, under 120 words.
            - You cannot buy, book or pay for anything, and you never ask for bank or card details.""";

    /** The answer, plus which tools were used to reach it (shown in the app, and checked by tests). */
    public record Answer(String text, List<String> toolsUsed) {
    }

    private final LlmClient llm;
    private final Toolbox toolbox;

    public MoneyAgent(LlmClient llm, Toolbox toolbox) {
        this.llm = llm;
        this.toolbox = toolbox;
    }

    public Answer answer(UUID accountId, List<LlmMessage> history, String question) {
        List<LlmMessage> conversation = new ArrayList<>(history);
        conversation.add(LlmMessage.user(question));
        List<String> toolsUsed = new ArrayList<>();

        for (int round = 0; round < MAX_ROUNDS; round++) {
            LlmReply reply = llm.reply(SYSTEM, conversation, toolbox.definitions(), MAX_TOKENS);
            conversation.add(new LlmMessage(LlmMessage.Role.ASSISTANT, reply.blocks()));

            if (!reply.wantsTools()) {
                String text = reply.text();
                return new Answer(text.isEmpty() ? "Sorry, I could not put an answer together. Please try again." : text, toolsUsed);
            }

            // Every tool request in this turn gets a result, in one message, as the API requires.
            List<Block> results = new ArrayList<>();
            for (Block.ToolUse request : reply.toolUses()) {
                toolsUsed.add(request.name());
                results.add(toolbox.run(accountId, request));
            }
            conversation.add(new LlmMessage(LlmMessage.Role.USER, results));
        }
        return new Answer("Sorry, that needed more steps than I am allowed. Try asking one thing at a time.", toolsUsed);
    }
}
