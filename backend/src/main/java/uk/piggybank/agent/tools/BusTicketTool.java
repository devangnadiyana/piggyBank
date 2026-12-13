package uk.piggybank.agent.tools;

import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import uk.piggybank.agent.AgentTool;
import uk.piggybank.ai.ToolDefinition;
import uk.piggybank.transport.TransportService;

import java.util.Map;
import java.util.UUID;

@Component
public class BusTicketTool implements AgentTool {

    private final TransportService transport;

    public BusTicketTool(TransportService transport) {
        this.transport = transport;
    }

    @Override
    public ToolDefinition definition() {
        return new ToolDefinition(
                "cheapest_bus_ticket",
                "The cheapest way to pay for the person's usual week of bus trips (singles, returns, day or week tickets), "
                        + "using the fares they entered. Use for questions about buses, tickets, fares or travel costs.",
                ToolDefinition.noInputs());
    }

    @Override
    public String run(UUID accountId, Map<String, Object> input) {
        if (transport.fares(accountId).isEmpty()) {
            return "No bus fares entered yet. They can be added in the app (single, return, day or week ticket prices).";
        }
        try {
            return transport.cheapest(accountId).describe();
        } catch (ResponseStatusException cannotWorkItOut) {
            return cannotWorkItOut.getReason();
        }
    }
}
