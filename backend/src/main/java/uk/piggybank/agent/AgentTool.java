package uk.piggybank.agent;

import uk.piggybank.ai.ToolDefinition;

import java.util.Map;
import java.util.UUID;

/**
 * One thing the agent can look up. Each tool is plain Java over piggyBank's own data, and
 * answers in a short paragraph of facts that the model then explains.
 *
 * Every tool only reads. None can buy, book, pay or change anything, so whatever the model asks
 * for, the worst it can do is look something up.
 */
public interface AgentTool {

    ToolDefinition definition();

    /**
     * @param accountId whose data to use. It comes from the login token, never from the model, so
     *                  the model cannot ask for someone else's data.
     * @param input     the inputs the model chose, shaped by definition().inputSchema()
     */
    String run(UUID accountId, Map<String, Object> input);
}
