package uk.piggybank.ai;

import java.util.Map;

/**
 * A tool as the model sees it: a name, a sentence saying when to use it, and a JSON Schema for
 * its inputs. The model never runs anything itself; it can only ask, and our code decides.
 */
public record ToolDefinition(String name, String description, Map<String, Object> inputSchema) {

    /** The schema for a tool that takes no inputs. */
    public static Map<String, Object> noInputs() {
        return Map.of("type", "object", "properties", Map.of());
    }
}
