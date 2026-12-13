package uk.piggybank.ai;

import java.util.List;

/**
 * A language model that can use tools. The agent talks to this, never to a provider directly.
 *
 *   AnthropicLlmClient  the real one
 *   ScriptedLlmClient   an offline stand-in that follows fixed rules: no key, no cost, the same
 *                       answer every time (in the agent package)
 *
 * ProviderConfig picks which one runs, so changing AI company means writing one new class.
 */
public interface LlmClient {

    /**
     * @param system       standing instructions: who the assistant is and the rules it follows
     * @param conversation the turns so far, oldest first
     * @param tools        the tools it may ask for; empty for plain writing
     * @param maxTokens    the longest reply allowed (a token is roughly three-quarters of a word)
     */
    LlmReply reply(String system, List<LlmMessage> conversation, List<ToolDefinition> tools, int maxTokens);
}
