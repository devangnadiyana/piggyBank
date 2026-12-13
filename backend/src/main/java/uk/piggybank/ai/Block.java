package uk.piggybank.ai;

import java.util.Map;

/**
 * One piece of a message in a conversation with a language model.
 *
 * A message is a list of blocks, because one turn can hold several things: the model can write
 * some words and ask for two tools at once, and the reply to it can carry two tool results.
 *
 * "sealed" means these three are the only kinds there will ever be, so a switch over a Block
 * can handle every case and the compiler checks that none is missed.
 */
public sealed interface Block permits Block.Text, Block.ToolUse, Block.ToolResult {

    /** Words. */
    record Text(String text) implements Block {
    }

    /** The model asking for a tool to be run: "call get_spending_summary with these inputs". */
    record ToolUse(String id, String name, Map<String, Object> input) implements Block {
    }

    /** The answer from running a tool, sent back to the model. toolUseId says which request it answers. */
    record ToolResult(String toolUseId, String content, boolean isError) implements Block {
    }
}
