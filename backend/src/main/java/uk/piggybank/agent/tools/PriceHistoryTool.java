package uk.piggybank.agent.tools;

import org.springframework.stereotype.Component;
import uk.piggybank.agent.AgentTool;
import uk.piggybank.ai.ToolDefinition;
import uk.piggybank.price.DealVerdict;
import uk.piggybank.price.PriceObservation;
import uk.piggybank.price.PriceService;
import uk.piggybank.price.Product;
import uk.piggybank.price.ProductService;
import uk.piggybank.price.Store;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static uk.piggybank.config.TimeConfig.UK;

@Component
public class PriceHistoryTool implements AgentTool {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM", Locale.UK);

    private final ProductService products;
    private final PriceService prices;

    public PriceHistoryTool(ProductService products, PriceService prices) {
        this.products = products;
        this.prices = prices;
    }

    @Override
    public ToolDefinition definition() {
        return new ToolDefinition(
                "get_price_history",
                "The newest price of a product at each shop where it has been seen, with its usual price there. "
                        + "Use to compare shops or to judge whether a price is good.",
                Map.of("type", "object",
                        "properties", Map.of("product", Map.of("type", "string",
                                "description", "The product, e.g. \"semi skimmed milk 4 pints\"")),
                        "required", List.of("product")));
    }

    @Override
    public String run(UUID accountId, Map<String, Object> input) {
        String query = input.get("product") instanceof String text ? text : "";
        List<Product> matches = products.search(query);
        if (matches.isEmpty()) {
            return "No product matching \"" + query + "\" has any prices yet.";
        }
        Product product = matches.getFirst();

        // History comes newest first, so the first price seen for each shop is its newest.
        Map<Store, PriceObservation> newestByStore = new LinkedHashMap<>();
        for (PriceObservation observation : prices.history(product.getId())) {
            newestByStore.putIfAbsent(observation.getStore(), observation);
        }
        if (newestByStore.isEmpty()) {
            return product.getName() + " has no prices yet.";
        }
        StringBuilder text = new StringBuilder(product.getName()).append(":\n");
        for (PriceObservation newest : newestByStore.values()) {
            DealVerdict verdict = prices.judge(newest);
            text.append("- ").append(newest.getStore().displayName()).append(", ")
                    .append(LocalDate.ofInstant(newest.getObservedAt(), UK).format(DAY)).append(": ")
                    .append(verdict.describe()).append('\n');
        }
        return text.toString().strip();
    }
}
