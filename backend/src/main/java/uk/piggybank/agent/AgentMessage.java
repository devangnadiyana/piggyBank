package uk.piggybank.agent;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** One line of a chat with the agent: the person's question or the agent's answer. */
@Entity
@Table(name = "agent_messages")
public class AgentMessage {

    public static final int TEXT_LIMIT = 8000;

    @Id
    private UUID id;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Column(name = "conversation_id", nullable = false)
    private UUID conversationId;

    /** "user" or "assistant". */
    @Column(nullable = false)
    private String role;

    @Column(nullable = false)
    private String text;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected AgentMessage() {
    }

    public AgentMessage(UUID accountId, UUID conversationId, String role, String text, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.accountId = accountId;
        this.conversationId = conversationId;
        this.role = role;
        this.text = text.length() <= TEXT_LIMIT ? text : text.substring(0, TEXT_LIMIT);
        this.createdAt = createdAt;
    }

    public String getRole() {
        return role;
    }

    public String getText() {
        return text;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
