package uk.piggybank.agent;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import uk.piggybank.ai.LlmMessage;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * A chat with the agent that remembers its earlier turns.
 *
 * Only the words are stored: each question and each final answer. Tool calls live inside one
 * turn, and each new question fetches fresh numbers anyway, so storing them would only add stale
 * figures to the conversation.
 */
@Service
public class AgentService {

    /** How many earlier messages (questions and answers) are sent back to the model. */
    static final int REMEMBERED = 10;

    public record Reply(UUID conversationId, String reply, List<String> toolsUsed) {
    }

    private final MoneyAgent agent;
    private final AgentMessageRepository messages;
    private final TransactionTemplate transactions;
    private final Clock clock;

    public AgentService(MoneyAgent agent, AgentMessageRepository messages, TransactionTemplate transactions, Clock clock) {
        this.agent = agent;
        this.messages = messages;
        this.transactions = transactions;
        this.clock = clock;
    }

    /**
     * @param conversationId null to start a new conversation
     */
    public Reply chat(UUID accountId, UUID conversationId, String question) {
        UUID conversation = conversationId != null ? conversationId : UUID.randomUUID();
        List<LlmMessage> history = conversationId == null ? List.of() : history(accountId, conversationId);

        // The model call happens outside any database transaction: it can take a few seconds.
        MoneyAgent.Answer answer = agent.answer(accountId, history, question);

        transactions.executeWithoutResult(status -> {
            messages.save(new AgentMessage(accountId, conversation, "user", question, clock.instant()));
            // One microsecond later (the smallest step Postgres stores), so the answer always sorts after its question.
            messages.save(new AgentMessage(accountId, conversation, "assistant", answer.text(), clock.instant().plusNanos(1000)));
        });
        return new Reply(conversation, answer.text(), answer.toolsUsed());
    }

    private List<LlmMessage> history(UUID accountId, UUID conversationId) {
        List<AgentMessage> newestFirst = messages.findTop20ByConversationIdAndAccountIdOrderByCreatedAtDesc(conversationId, accountId);
        List<AgentMessage> recent = new ArrayList<>(newestFirst.subList(0, Math.min(REMEMBERED, newestFirst.size())));
        Collections.reverse(recent);   // oldest first, as the model expects
        // A conversation sent to the model must start with the person, so a leading answer is dropped.
        while (!recent.isEmpty() && !"user".equals(recent.getFirst().getRole())) {
            recent.removeFirst();
        }
        return recent.stream()
                .map(message -> "user".equals(message.getRole())
                        ? LlmMessage.user(message.getText())
                        : LlmMessage.assistant(message.getText()))
                .toList();
    }
}
