package uk.piggybank.finance.notion;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Turns whatever a person copied from Notion (a page link or an id) into the id the API wants. */
public final class NotionIds {

    /** 32 hex digits, with or without the dashes of a UUID, at the end of the link's path. */
    private static final Pattern ID = Pattern.compile(
            "([0-9a-fA-F]{8})-?([0-9a-fA-F]{4})-?([0-9a-fA-F]{4})-?([0-9a-fA-F]{4})-?([0-9a-fA-F]{12})$");

    private NotionIds() {
    }

    /**
     * Reads "https://www.notion.so/piggyBank-Money-1a2b3c4d5e6f47a8b9c0d1e2f3a4b5c6?pvs=4",
     * "1a2b3c4d5e6f47a8b9c0d1e2f3a4b5c6" or "1a2b3c4d-5e6f-47a8-b9c0-d1e2f3a4b5c6".
     *
     * @return the id as 8-4-4-4-12 lower-case hex
     */
    public static String parse(String pageOrLink) {
        String text = pageOrLink == null ? "" : pageOrLink.strip();
        int queryStart = text.indexOf('?');
        if (queryStart >= 0) {
            text = text.substring(0, queryStart);
        }
        int fragmentStart = text.indexOf('#');
        if (fragmentStart >= 0) {
            text = text.substring(0, fragmentStart);
        }
        if (text.endsWith("/")) {
            text = text.substring(0, text.length() - 1);
        }
        Matcher match = ID.matcher(text);
        if (!match.find()) {
            throw new IllegalArgumentException("Not a Notion page link or id: " + pageOrLink);
        }
        return String.join("-", match.group(1), match.group(2), match.group(3), match.group(4), match.group(5))
                .toLowerCase(Locale.ROOT);
    }
}
