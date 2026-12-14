package uk.piggybank.finance.notion;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static uk.piggybank.finance.notion.NotionClient.list;
import static uk.piggybank.finance.notion.NotionClient.map;

/**
 * Reads values out of a Notion row (a "page"), forgivingly.
 *
 * In Notion, a row's properties arrive as {"Amount": {"type": "number", "number": 12.5}, ...}. A
 * column a person retyped as text, or turned into a formula, still gives a value here, so a small
 * change to the page does not break piggyBank.
 */
final class NotionValues {

    private NotionValues() {
    }

    /** A column by name, ignoring capitals and spaces around it. Empty if the row has no such column. */
    static Map<String, Object> column(Map<String, Object> row, String name) {
        String wanted = normalise(name);
        for (Map.Entry<String, Object> entry : map(row.get("properties")).entrySet()) {
            if (normalise(entry.getKey()).equals(wanted)) {
                return map(entry.getValue());
            }
        }
        return Map.of();
    }

    /** The row's title (its name), whatever the title column is called. */
    static String title(Map<String, Object> row) {
        for (Object value : map(row.get("properties")).values()) {
            Map<String, Object> property = map(value);
            if ("title".equals(property.get("type"))) {
                return text(property);
            }
        }
        return "";
    }

    /** Text from a title, text, select, status or formula column. Empty when there is none. */
    static String text(Map<String, Object> property) {
        Object type = property.get("type");
        if (type == null) {
            return "";
        }
        Object value = property.get(type.toString());
        return switch (type.toString()) {
            case "title", "rich_text" -> plainText(list(value));
            case "select", "status" -> String.valueOf(map(value).getOrDefault("name", "")).strip();
            case "multi_select" -> list(value).isEmpty() ? "" : String.valueOf(map(list(value).getFirst()).getOrDefault("name", "")).strip();
            case "formula" -> map(value).get("string") instanceof String string ? string.strip() : "";
            default -> "";
        };
    }

    /** A number from a number, formula, rollup or text column. Null when the cell is empty. */
    static BigDecimal number(Map<String, Object> property) {
        Object type = property.get("type");
        if (type == null) {
            return null;
        }
        Object value = switch (type.toString()) {
            case "number" -> property.get("number");
            case "formula", "rollup" -> map(property.get(type.toString())).get("number");
            case "rich_text", "title" -> text(property).replace("£", "").replace(",", "").strip();
            default -> null;
        };
        if (value instanceof Number number) {
            return new BigDecimal(number.toString());
        }
        if (value instanceof String string && !string.isEmpty()) {
            try {
                return new BigDecimal(string);
            } catch (NumberFormatException notANumber) {
                return null;
            }
        }
        return null;
    }

    /** The (start) date of a date or formula column. Null when the cell is empty. */
    static LocalDate date(Map<String, Object> property) {
        Object type = property.get("type");
        if (type == null) {
            return null;
        }
        Map<String, Object> date = switch (type.toString()) {
            case "date" -> map(property.get("date"));
            case "formula" -> map(map(property.get("formula")).get("date"));
            default -> Map.of();
        };
        return date.get("start") instanceof String start && start.length() >= 10 ? parseDay(start.substring(0, 10)) : null;
    }

    /** When the row was last edited in Notion. */
    static Instant lastEdited(Map<String, Object> row) {
        return row.get("last_edited_time") instanceof String time ? Instant.parse(time) : Instant.EPOCH;
    }

    /** The day the row was created in Notion, for a spend logged without a date. */
    static LocalDate createdOn(Map<String, Object> row) {
        return row.get("created_time") instanceof String time ? parseDay(time.substring(0, 10)) : null;
    }

    static String normalise(String name) {
        return name.strip().toLowerCase(Locale.ROOT).replace("&", "and").replaceAll("\\s+", " ");
    }

    private static String plainText(List<Object> parts) {
        StringBuilder text = new StringBuilder();
        for (Object part : parts) {
            Object plain = map(part).get("plain_text");
            if (plain != null) {
                text.append(plain);
            }
        }
        return text.toString().strip();
    }

    private static LocalDate parseDay(String day) {
        try {
            return LocalDate.parse(day);
        } catch (DateTimeParseException notADate) {
            return null;
        }
    }
}
