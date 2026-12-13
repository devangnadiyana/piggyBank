package uk.piggybank.agent.tools;

import org.springframework.stereotype.Component;
import uk.piggybank.agent.AgentTool;
import uk.piggybank.ai.ToolDefinition;
import uk.piggybank.watch.WatchlistService;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class WatchlistDealsTool implements AgentTool {

    private final WatchlistService watchlist;

    public WatchlistDealsTool(WatchlistService watchlist) {
        this.watchlist = watchlist;
    }

    @Override
    public ToolDefinition definition() {
        return new ToolDefinition(
                "get_watchlist_deals",
                "Every product on the person's watchlist with its newest price, the shop, and whether that price is a "
                        + "genuine drop against its usual price. Use for questions about deals, offers or what to buy now.",
                ToolDefinition.noInputs());
    }

    @Override
    public String run(UUID accountId, Map<String, Object> input) {
        List<WatchlistService.WatchView> items = watchlist.list(accountId);
        if (items.isEmpty()) {
            return "The watchlist is empty. Products can be added to it in the app.";
        }
        StringBuilder text = new StringBuilder();
        for (WatchlistService.WatchView item : items) {
            text.append("- ").append(item.productName());
            if (item.latestStore() != null) {
                text.append(" at ").append(item.latestStore());
            }
            text.append(": ").append(item.summary());
            if (item.targetPrice() != null) {
                text.append(" Target: £").append(item.targetPrice()).append('.');
            }
            text.append('\n');
        }
        return text.toString().strip();
    }
}
