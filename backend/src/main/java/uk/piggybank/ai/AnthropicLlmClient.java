package uk.piggybank.ai;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The real LlmClient: turns our Blocks into Anthropic's JSON and back.
 *
 * A request looks like:
 *   { "model": "...", "max_tokens": 800, "system": "...",
 *     "messages": [ { "role": "user", "content": [ { "type": "text", "text": "..." } ] } ],
 *     "tools": [ { "name": "...", "description": "...", "input_schema": { ... } } ] }
 *
 * and a reply holds content blocks of type "text" or "tool_use". Other block types (such as
 * "thinking") are skipped.
 */
public class AnthropicLlmClient implements LlmClient {

    private final AnthropicMessages api;
    private final String model;

    public AnthropicLlmClient(AnthropicMessages api, String model) {
        this.api = api;
        this.model = model;
    }

    @Override
    public LlmReply reply(String system, List<LlmMessage> conversation, List<ToolDefinition> tools, int maxTokens) {
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("model", model);
        request.put("max_tokens", maxTokens);
        request.put("system", system);
        request.put("messages", conversation.stream().map(AnthropicLlmClient::toJson).toList());
        if (!tools.isEmpty()) {
            request.put("tools", tools.stream()
                    .map(tool -> Map.of("name", tool.name(), "description", tool.description(), "input_schema", tool.inputSchema()))
                    .toList());
        }
        // Short, tool-driven answers do not need extended thinking, and it costs time and tokens.
        request.put("thinking", Map.of("type", "disabled"));
        return fromJson(api.send(request));
    }

    static Map<String, Object> toJson(LlmMessage message) {
        List<Map<String, Object>> content = new ArrayList<>();
        for (Block block : message.blocks()) {
            switch (block) {
                case Block.Text text -> content.add(Map.of("type", "text", "text", text.text()));
                case Block.ToolUse use -> content.add(Map.of(
                        "type", "tool_use", "id", use.id(), "name", use.name(), "input", use.input()));
                case Block.ToolResult result -> {
                    Map<String, Object> json = new LinkedHashMap<>();
                    json.put("type", "tool_result");
                    json.put("tool_use_id", result.toolUseId());
                    json.put("content", result.content());
                    if (result.isError()) {
                        json.put("is_error", true);
                    }
                    content.add(json);
                }
            }
        }
        return Map.of("role", message.role() == LlmMessage.Role.USER ? "user" : "assistant", "content", content);
    }

    @SuppressWarnings("unchecked")
    static LlmReply fromJson(Map<String, Object> response) {
        List<Block> blocks = new ArrayList<>();
        if (response.get("content") instanceof List<?> content) {
            for (Object item : content) {
                if (!(item instanceof Map<?, ?> block)) {
                    continue;
                }
                Object type = block.get("type");
                if ("text".equals(type) && block.get("text") instanceof String text) {
                    blocks.add(new Block.Text(text));
                } else if ("tool_use".equals(type)) {
                    Map<String, Object> input = block.get("input") instanceof Map<?, ?> map
                            ? (Map<String, Object>) map
                            : Map.of();
                    blocks.add(new Block.ToolUse((String) block.get("id"), (String) block.get("name"), input));
                }
            }
        }
        return new LlmReply(blocks, (String) response.get("stop_reason"));
    }
}
