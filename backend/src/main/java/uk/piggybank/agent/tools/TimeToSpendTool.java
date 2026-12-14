package uk.piggybank.agent.tools;

import org.springframework.stereotype.Component;
import uk.piggybank.agent.AgentTool;
import uk.piggybank.ai.ToolDefinition;
import uk.piggybank.money.Money;
import uk.piggybank.outlook.OutlookService;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class TimeToSpendTool implements AgentTool {

    private final OutlookService outlooks;

    public TimeToSpendTool(OutlookService outlooks) {
        this.outlooks = outlooks;
    }

    @Override
    public ToolDefinition definition() {
        return new ToolDefinition(
                "time_to_spend",
                "How long an amount of money lasts at the person's usual pace of spending, with and without bills. "
                        + "Use for questions like 'how long would £500 last?' or 'how long until I spend £200?'.",
                Map.of("type", "object",
                        "properties", Map.of("amount", Map.of("type", "string",
                                "description", "The amount in pounds, like 500 or 120.50.")),
                        "required", List.of("amount")));
    }

    @Override
    public String run(UUID accountId, Map<String, Object> input) {
        Money amount;
        try {
            amount = Money.parse(String.valueOf(input.get("amount")));
        } catch (IllegalArgumentException unreadable) {
            return "amount must be an amount in pounds, like 500 or 120.50.";
        }
        if (!amount.isPositive()) {
            return "amount must be more than £0.";
        }
        return outlooks.timeToSpend(accountId, amount).describe();
    }
}
