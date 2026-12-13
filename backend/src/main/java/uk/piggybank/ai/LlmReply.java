package uk.piggybank.ai;

import java.util.List;

/**
 * What the model said back.
 *
 * @param blocks     its words and any tool requests, in order
 * @param stopReason why it stopped: "end_turn" (finished), "tool_use" (wants tools run),
 *                   "max_tokens" (ran out of room)
 */
public record LlmReply(List<Block> blocks, String stopReason) {

    /** All the words, joined. Empty if the model only asked for tools. */
    public String text() {
        StringBuilder words = new StringBuilder();
        for (Block block : blocks) {
            if (block instanceof Block.Text text) {
                words.append(text.text());
            }
        }
        return words.toString().strip();
    }

    public List<Block.ToolUse> toolUses() {
        return blocks.stream()
                .filter(Block.ToolUse.class::isInstance)
                .map(Block.ToolUse.class::cast)
                .toList();
    }

    public boolean wantsTools() {
        return !toolUses().isEmpty();
    }
}
