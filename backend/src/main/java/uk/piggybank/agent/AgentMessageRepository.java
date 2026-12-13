package uk.piggybank.agent;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AgentMessageRepository extends JpaRepository<AgentMessage, UUID> {

    /** The newest messages of one of this person's conversations, newest first. */
    List<AgentMessage> findTop20ByConversationIdAndAccountIdOrderByCreatedAtDesc(UUID conversationId, UUID accountId);
}
