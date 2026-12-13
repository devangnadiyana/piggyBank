package uk.piggybank.receipt;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import uk.piggybank.ai.AnthropicMessages;
import uk.piggybank.money.Money;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads a receipt photo with a vision model.
 *
 * Asking a model for JSON in plain words works most of the time. To make it work every time,
 * the request offers one tool, record_receipt, whose inputs are exactly the fields we want, and
 * then forces the model to call it ("tool_choice"). The model's "call" is therefore always
 * well-formed JSON in our shape, and this class just reads the inputs back.
 *
 * Amounts are asked for in whole pence, so no decimal point ever passes through the model.
 */
public class AnthropicReceiptReader implements ReceiptReader {

    static final String TOOL = "record_receipt";

    static final String SYSTEM = """
            You read photos of UK shop receipts and record exactly what is printed.
            All amounts are whole pence (integers): £1.45 is 145.
            For each line:
            - description: the text as printed.
            - product_name: the product as a shopper would name it, expanding abbreviations
              ("TESCO SS MLK 4PT" becomes "Tesco Semi Skimmed Milk 4 Pints"). Use an empty string
              for lines that are not products: discounts, savings, bags, deposits.
            - quantity: how many were bought; 1 if not shown.
            - unit_price_pence: the price of one.
            - line_total_pence: the line's amount; negative for discounts and savings.
            total_pence is the final amount paid, as printed.
            purchased_on is the date printed, as YYYY-MM-DD, or an empty string if there is none.
            If the image is not a receipt, record an empty store_name and no lines.""";

    static final Map<String, Object> SCHEMA = Map.of(
            "type", "object",
            "properties", Map.of(
                    "store_name", Map.of("type", "string"),
                    "purchased_on", Map.of("type", "string"),
                    "total_pence", Map.of("type", "integer"),
                    "lines", Map.of(
                            "type", "array",
                            "items", Map.of(
                                    "type", "object",
                                    "properties", Map.of(
                                            "description", Map.of("type", "string"),
                                            "product_name", Map.of("type", "string"),
                                            "quantity", Map.of("type", "integer", "minimum", 1),
                                            "unit_price_pence", Map.of("type", "integer"),
                                            "line_total_pence", Map.of("type", "integer")),
                                    "required", List.of("description", "quantity", "unit_price_pence", "line_total_pence")))),
            "required", List.of("store_name", "total_pence", "lines"));

    private final AnthropicMessages api;
    private final String model;

    public AnthropicReceiptReader(AnthropicMessages api, String model) {
        this.api = api;
        this.model = model;
    }

    @Override
    public ReadReceipt read(byte[] image, String mediaType) {
        Map<String, Object> photo = Map.of(
                "type", "image",
                "source", Map.of("type", "base64", "media_type", mediaType, "data", Base64.getEncoder().encodeToString(image)));
        Map<String, Object> ask = Map.of("type", "text", "text", "Read this receipt and record it with the " + TOOL + " tool.");

        Map<String, Object> request = new LinkedHashMap<>();
        request.put("model", model);
        request.put("max_tokens", 4000);
        request.put("system", SYSTEM);
        request.put("messages", List.of(Map.of("role", "user", "content", List.of(photo, ask))));
        request.put("tools", List.of(Map.of(
                "name", TOOL,
                "description", "Records every line of a shop receipt.",
                "input_schema", SCHEMA)));
        request.put("tool_choice", Map.of("type", "tool", "name", TOOL));
        request.put("thinking", Map.of("type", "disabled"));

        return parse(toolInput(api.send(request)));
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> toolInput(Map<String, Object> response) {
        if (response.get("content") instanceof List<?> content) {
            for (Object item : content) {
                if (item instanceof Map<?, ?> block
                        && "tool_use".equals(block.get("type"))
                        && TOOL.equals(block.get("name"))
                        && block.get("input") instanceof Map<?, ?> input) {
                    return (Map<String, Object>) input;
                }
            }
        }
        throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The AI did not return a receipt.");
    }

    /** Turns the tool's inputs into a ReadReceipt, tolerating missing or oddly typed values. */
    static ReadReceipt parse(Map<String, Object> input) {
        List<ReadReceipt.Line> lines = new ArrayList<>();
        if (input.get("lines") instanceof List<?> items) {
            for (Object item : items) {
                if (item instanceof Map<?, ?> line) {
                    lines.add(new ReadReceipt.Line(
                            text(line.get("description")),
                            text(line.get("product_name")),
                            (int) Math.max(1, whole(line.get("quantity"), 1)),
                            Money.ofPence(whole(line.get("unit_price_pence"), 0)),
                            Money.ofPence(whole(line.get("line_total_pence"), 0))));
                }
            }
        }
        return new ReadReceipt(text(input.get("store_name")), date(input.get("purchased_on")),
                Money.ofPence(whole(input.get("total_pence"), 0)), lines);
    }

    private static String text(Object value) {
        return value instanceof String text ? text.strip() : "";
    }

    /** JSON numbers can arrive as Integer, Long or even Double; all become a long. */
    private static long whole(Object value, long otherwise) {
        return value instanceof Number number ? Math.round(number.doubleValue()) : otherwise;
    }

    private static LocalDate date(Object value) {
        if (!(value instanceof String text) || text.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(text.strip());
        } catch (DateTimeParseException unreadable) {
            return null;
        }
    }
}
