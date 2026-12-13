package uk.piggybank.ai;

import java.util.List;

/** One turn of a conversation: who said it, and what (see Block). */
public record LlmMessage(Role role, List<Block> blocks) {

    public enum Role {
        USER,
        ASSISTANT
    }

    public static LlmMessage user(String text) {
        return new LlmMessage(Role.USER, List.of(new Block.Text(text)));
    }

    public static LlmMessage assistant(String text) {
        return new LlmMessage(Role.ASSISTANT, List.of(new Block.Text(text)));
    }
}
