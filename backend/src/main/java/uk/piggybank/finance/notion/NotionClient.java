package uk.piggybank.finance.notion;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;
import uk.piggybank.finance.FinanceSourceException;

import java.net.URI;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * The few calls piggyBank makes to the Notion API: find the tables on a page and read their rows.
 * It only ever reads; nothing here can change a Notion page.
 *
 * Notion versions its API by date, sent in the Notion-Version header, so a change on Notion's side
 * cannot quietly change the answers this class reads. A database holds one or more "data
 * sources"; rows are read from a data source, so each table's data source is looked up first.
 */
public class NotionClient {

    /** Notion's largest page of results. */
    private static final int PAGE_SIZE = 100;

    /**
     * Blocks that can hold a table further down the same page: columns, toggles, callouts, quotes
     * and toggle headings. Sub-pages are not looked into: they are pages of their own.
     */
    private static final Set<String> HOLDERS = Set.of("column_list", "column", "toggle", "callout", "quote",
            "heading_1", "heading_2", "heading_3");

    /** How far down to look: a toggle inside a column is three levels below the page. */
    private static final int DEEPEST = 3;

    /** The most holders opened on one page, so a busy page cannot use up Notion's rate limit. */
    private static final int MOST_HOLDERS = 30;

    /** One table found on a page. */
    public record ChildDatabase(String id, String title) {
    }

    private record Holder(String id, int depth) {
    }

    private final RestClient http;
    private final String baseUrl;
    private final String token;
    private final String version;

    public NotionClient(RestClient http, String baseUrl, String token, String version) {
        this.http = http;
        this.baseUrl = baseUrl;
        this.token = token;
        this.version = version;
    }

    /**
     * The tables (inline or full-page databases) on a page, including those inside columns,
     * toggles and callouts. The page is read level by level, so a table placed directly on the
     * page comes before one tucked further down.
     */
    public List<ChildDatabase> childDatabases(String pageId) {
        List<ChildDatabase> found = new ArrayList<>();
        Deque<Holder> toOpen = new ArrayDeque<>();
        toOpen.add(new Holder(pageId, 0));
        int holdersLeft = MOST_HOLDERS;
        while (!toOpen.isEmpty()) {
            Holder holder = toOpen.poll();
            for (Map<String, Object> block : children(holder.id())) {
                Object type = block.get("type");
                if ("child_database".equals(type)) {
                    found.add(new ChildDatabase(String.valueOf(block.get("id")),
                            String.valueOf(map(block.get("child_database")).getOrDefault("title", ""))));
                } else if (HOLDERS.contains(type) && Boolean.TRUE.equals(block.get("has_children"))
                        && holder.depth() < DEEPEST && holdersLeft > 0) {
                    holdersLeft--;
                    toOpen.add(new Holder(String.valueOf(block.get("id")), holder.depth() + 1));
                }
            }
        }
        return found;
    }

    /** The blocks directly inside a page or block, every page of them. */
    private List<Map<String, Object>> children(String blockId) {
        List<Map<String, Object>> blocks = new ArrayList<>();
        String cursor = null;
        do {
            UriComponentsBuilder uri = UriComponentsBuilder.fromUriString(baseUrl)
                    .path("/v1/blocks/{id}/children")
                    .queryParam("page_size", PAGE_SIZE);
            if (cursor != null) {
                uri.queryParam("start_cursor", cursor);
            }
            Map<String, Object> page = get(uri.encode().buildAndExpand(blockId).toUri());
            for (Object result : list(page.get("results"))) {
                blocks.add(map(result));
            }
            cursor = nextCursor(page);
        } while (cursor != null);
        return blocks;
    }

    /** A table's first data source, which is where its rows live. */
    public String dataSourceId(String databaseId) {
        Map<String, Object> database = get(UriComponentsBuilder.fromUriString(baseUrl)
                .path("/v1/databases/{id}").encode().buildAndExpand(databaseId).toUri());
        List<Object> sources = list(database.get("data_sources"));
        if (sources.isEmpty()) {
            throw new FinanceSourceException("A Notion table on the money page has no data in it that piggyBank can read.");
        }
        return String.valueOf(map(sources.getFirst()).get("id"));
    }

    /** Every row (page) of a data source, following Notion's pages of results. */
    public List<Map<String, Object>> rows(String dataSourceId) {
        URI uri = UriComponentsBuilder.fromUriString(baseUrl)
                .path("/v1/data_sources/{id}/query").encode().buildAndExpand(dataSourceId).toUri();
        List<Map<String, Object>> rows = new ArrayList<>();
        String cursor = null;
        do {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("page_size", PAGE_SIZE);
            if (cursor != null) {
                body.put("start_cursor", cursor);
            }
            Map<String, Object> page = post(uri, body);
            for (Object result : list(page.get("results"))) {
                rows.add(map(result));
            }
            cursor = nextCursor(page);
        } while (cursor != null);
        return rows;
    }

    private Map<String, Object> get(URI uri) {
        return call(() -> http.get().uri(uri)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header("Notion-Version", version)
                .retrieve()
                .body(Map.class));
    }

    private Map<String, Object> post(URI uri, Map<String, Object> body) {
        return call(() -> http.post().uri(uri)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header("Notion-Version", version)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(Map.class));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> call(Supplier<Map> request) {
        try {
            Map<String, Object> answer = request.get();
            return answer == null ? Map.of() : answer;
        } catch (RestClientResponseException refused) {
            throw new FinanceSourceException(explain(refused.getStatusCode().value(), notionMessage(refused)), refused);
        } catch (ResourceAccessException unreachable) {
            throw new FinanceSourceException("Could not reach Notion: " + unreachable.getMessage(), unreachable);
        }
    }

    /** What a Notion error means for the person, and what to do about it. */
    static String explain(int status, String notionMessage) {
        return switch (status) {
            case 401 -> "Notion did not accept the token. Check NOTION_TOKEN is the piggyBank connection's API token.";
            case 403 -> "The piggyBank connection in Notion is not allowed to read the page. Give it the Read content capability.";
            case 404 -> "Notion could not find the money page or one of its tables. Share the page with your "
                    + "piggyBank connection: open the page, then ••• → Connections.";
            case 429 -> "Notion asked piggyBank to slow down. It will try again at the next sync.";
            default -> status >= 500
                    ? "Notion had a problem (status " + status + "). piggyBank will try again at the next sync."
                    : "Notion refused the request (status " + status + ")" + (notionMessage.isEmpty() ? "." : ": " + notionMessage);
        };
    }

    private static String notionMessage(RestClientResponseException refused) {
        try {
            Map<?, ?> error = refused.getResponseBodyAs(Map.class);
            return error != null && error.get("message") instanceof String message ? message : "";
        } catch (RuntimeException notJson) {
            return "";
        }
    }

    private static String nextCursor(Map<String, Object> page) {
        return Boolean.TRUE.equals(page.get("has_more")) && page.get("next_cursor") instanceof String cursor ? cursor : null;
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> map(Object value) {
        return value instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
    }

    @SuppressWarnings("unchecked")
    static List<Object> list(Object value) {
        return value instanceof List<?> list ? (List<Object>) list : List.of();
    }
}
