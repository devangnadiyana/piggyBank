package uk.piggybank.agent;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import uk.piggybank.ai.Block;
import uk.piggybank.ai.ToolDefinition;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Every AgentTool in the app, found by name.
 *
 * Spring passes in all the beans that implement AgentTool, so adding a tool to the agent is one
 * new class with @Component and nothing else.
 */
@Component
public class Toolbox {

    private static final Logger log = LoggerFactory.getLogger(Toolbox.class);

    private final Map<String, AgentTool> toolsByName = new LinkedHashMap<>();

    public Toolbox(List<AgentTool> tools) {
        for (AgentTool tool : tools) {
            toolsByName.put(tool.definition().name(), tool);
        }
    }

    public List<ToolDefinition> definitions() {
        return toolsByName.values().stream().map(AgentTool::definition).toList();
    }

    /**
     * Runs the tool the model asked for and wraps the answer as a ToolResult.
     *
     * An unknown tool or a tool that fails does not crash the conversation: the model is told
     * what went wrong (isError = true) and can apologise or try something else.
     */
    public Block.ToolResult run(UUID accountId, Block.ToolUse request) {
        AgentTool tool = toolsByName.get(request.name());
        if (tool == null) {
            return new Block.ToolResult(request.id(), "There is no tool called " + request.name() + ".", true);
        }
        try {
            return new Block.ToolResult(request.id(), tool.run(accountId, request.input()), false);
        } catch (RuntimeException failed) {
            log.warn("Tool {} failed: {}", request.name(), failed.getMessage());
            return new Block.ToolResult(request.id(), "The " + request.name() + " tool failed. Say that the data could not be loaded.", true);
        }
    }
}
