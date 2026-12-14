package uk.piggybank.agent.tools;

import org.springframework.stereotype.Component;
import uk.piggybank.agent.AgentTool;
import uk.piggybank.ai.ToolDefinition;
import uk.piggybank.outlook.OutlookService;

import java.util.Map;
import java.util.UUID;

@Component
public class CutBackTool implements AgentTool {

    private final OutlookService outlooks;

    public CutBackTool(OutlookService outlooks) {
        this.outlooks = outlooks;
    }

    @Override
    public ToolDefinition definition() {
        return new ToolDefinition(
                "get_ways_to_cut_back",
                "Where the person's everyday money goes each week by category (with rises and falls against the four "
                        + "weeks before), what cutting the biggest categories by a quarter would save per week and per "
                        + "year, and their regular costs to review. Use for questions about saving money, spending less, "
                        + "reducing spending or where the money goes.",
                ToolDefinition.noInputs());
    }

    @Override
    public String run(UUID accountId, Map<String, Object> input) {
        return outlooks.outlook(accountId).describeCutbacks();
    }
}
