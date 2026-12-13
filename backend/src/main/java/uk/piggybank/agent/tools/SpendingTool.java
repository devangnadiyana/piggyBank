package uk.piggybank.agent.tools;

import org.springframework.stereotype.Component;
import uk.piggybank.agent.AgentTool;
import uk.piggybank.ai.ToolDefinition;
import uk.piggybank.spending.SpendingService;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.UUID;

@Component
public class SpendingTool implements AgentTool {

    private final SpendingService spending;
    private final Clock clock;

    public SpendingTool(SpendingService spending, Clock clock) {
        this.spending = spending;
        this.clock = clock;
    }

    @Override
    public ToolDefinition definition() {
        return new ToolDefinition(
                "get_spending_summary",
                "This week's spending (Monday to Sunday) on food, transport and other things, the weekly food budget, "
                        + "and how much is left per day. Use for any question about budget, spending or money left.",
                Map.of("type", "object", "properties", Map.of(
                        "week_of", Map.of("type", "string",
                                "description", "Any date in the week wanted, as YYYY-MM-DD. Leave out for this week."))));
    }

    @Override
    public String run(UUID accountId, Map<String, Object> input) {
        LocalDate day = LocalDate.now(clock);
        if (input.get("week_of") instanceof String text && !text.isBlank()) {
            try {
                day = LocalDate.parse(text.strip());
            } catch (DateTimeParseException unreadable) {
                return "week_of must be a date like 2026-12-14.";
            }
        }
        return spending.week(accountId, day).describe();
    }
}
