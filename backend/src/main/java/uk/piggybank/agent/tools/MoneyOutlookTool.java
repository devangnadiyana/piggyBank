package uk.piggybank.agent.tools;

import org.springframework.stereotype.Component;
import uk.piggybank.agent.AgentTool;
import uk.piggybank.ai.ToolDefinition;
import uk.piggybank.outlook.OutlookService;

import java.util.Map;
import java.util.UUID;

@Component
public class MoneyOutlookTool implements AgentTool {

    private final OutlookService outlooks;

    public MoneyOutlookTool(OutlookService outlooks) {
        this.outlooks = outlooks;
    }

    @Override
    public ToolDefinition definition() {
        return new ToolDefinition(
                "get_money_outlook",
                "Where the person's money is heading, from their money page: money to spend and savings, everyday "
                        + "spending per week and its trend, this week's expected spending, what is safe to spend until "
                        + "payday, the lowest balance in the next 8 weeks and whether money runs out, bills coming up, "
                        + "savings goals, and heads-ups. Use for questions about the future, affording things, payday, "
                        + "balances, goals, or how long money will last.",
                ToolDefinition.noInputs());
    }

    @Override
    public String run(UUID accountId, Map<String, Object> input) {
        return outlooks.outlook(accountId).describe();
    }
}
