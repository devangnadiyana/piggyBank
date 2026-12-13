package uk.piggybank.agent.tools;

import org.springframework.stereotype.Component;
import uk.piggybank.agent.AgentTool;
import uk.piggybank.ai.ToolDefinition;
import uk.piggybank.price.PriceService;
import uk.piggybank.price.Product;
import uk.piggybank.price.ProductService;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class ProductSearchTool implements AgentTool {

    private final ProductService products;
    private final PriceService prices;

    public ProductSearchTool(ProductService products, PriceService prices) {
        this.products = products;
        this.prices = prices;
    }

    @Override
    public ToolDefinition definition() {
        return new ToolDefinition(
                "search_products",
                "Finds products piggyBank knows by name, with each one's newest price. Use when unsure of a product's exact name.",
                Map.of("type", "object",
                        "properties", Map.of("query", Map.of("type", "string", "description", "Words in the product's name")),
                        "required", List.of("query")));
    }

    @Override
    public String run(UUID accountId, Map<String, Object> input) {
        String query = input.get("query") instanceof String text ? text : "";
        List<Product> matches = products.search(query);
        if (matches.isEmpty()) {
            return "No products match \"" + query + "\".";
        }
        StringBuilder text = new StringBuilder();
        for (Product product : matches.subList(0, Math.min(10, matches.size()))) {
            text.append("- ").append(product.getName());
            prices.latest(product.getId()).ifPresent(latest -> text.append(": newest price ")
                    .append(latest.getPrice()).append(" at ").append(latest.getStore().displayName()));
            text.append('\n');
        }
        return text.toString().strip();
    }
}
