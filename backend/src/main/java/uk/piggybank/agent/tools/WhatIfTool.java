package uk.piggybank.agent.tools;

import org.springframework.stereotype.Component;
import uk.piggybank.agent.AgentTool;
import uk.piggybank.ai.ToolDefinition;
import uk.piggybank.money.Money;
import uk.piggybank.outlook.Adjustment;
import uk.piggybank.outlook.OutlookService;

import java.util.Map;
import java.util.UUID;

@Component
public class WhatIfTool implements AgentTool {

    private final OutlookService outlooks;

    public WhatIfTool(OutlookService outlooks) {
        this.outlooks = outlooks;
    }

    @Override
    public ToolDefinition definition() {
        return new ToolDefinition(
                "what_if",
                "What a change would do to the person's money: cutting one spending category by a percentage from now "
                        + "on, and/or a one-off spend today. Shows the new weekly spending, safe to spend until payday, the "
                        + "balance in 8 weeks, whether money runs out, and goal changes. Use for 'what if I...' or 'can I "
                        + "afford...' questions about a specific purchase or cut.",
                Map.of("type", "object", "properties", Map.of(
                        "cut_category", Map.of("type", "string",
                                "description", "A spending category to cut, as the person labels it, like 'Eating out'."),
                        "cut_percent", Map.of("type", "integer",
                                "description", "How much of that category to cut, from 1 to 100. Defaults to 25."),
                        "one_off_amount", Map.of("type", "string",
                                "description", "A one-off spend today in pounds, like 120 or 89.99."))));
    }

    @Override
    public String run(UUID accountId, Map<String, Object> input) {
        String category = input.get("cut_category") instanceof String text && !text.isBlank() ? text.strip() : null;
        int percent = 25;
        if (input.get("cut_percent") instanceof Number number) {
            percent = number.intValue();
        }
        if (percent < 1 || percent > 100) {
            return "cut_percent must be between 1 and 100.";
        }
        Money oneOff = Money.ZERO;
        if (input.get("one_off_amount") != null && !String.valueOf(input.get("one_off_amount")).isBlank()) {
            try {
                oneOff = Money.parse(String.valueOf(input.get("one_off_amount")));
            } catch (IllegalArgumentException unreadable) {
                return "one_off_amount must be an amount in pounds, like 120 or 89.99.";
            }
            if (oneOff.isNegative()) {
                return "one_off_amount cannot be negative.";
            }
        }
        if (category == null && oneOff.isZero()) {
            return "Say what to change: cut_category, one_off_amount, or both.";
        }
        try {
            return outlooks.whatIf(accountId, new Adjustment(category, category == null ? 0 : percent, oneOff)).describe();
        } catch (IllegalArgumentException unknownCategory) {
            return unknownCategory.getMessage();
        }
    }
}
