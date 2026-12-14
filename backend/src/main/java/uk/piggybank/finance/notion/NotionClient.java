package uk.piggybank.finance.notion;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;
import uk.piggybank.finance.FinanceSourceException;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The few calls piggyBank makes to the Notion API: find the tables on a page, read their rows,
 * and (once, at setup) create the tables.
 *
 * Notion versions its API by date, sent in the Notion-Version header, so a change on Notion's side
 * cannot quietly change the answers this class reads. A database holds one or more "data
 * sources"; rows are read from a data source, so each table's data source is looked up first.
 */
public class NotionClient {

    /** Notion's largest page of results. */
    private static final int PAGE_SIZE = 100;

    /** One table found on a page. */
    public record ChildDatabase(String id, String title) {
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

    /** The tables (inline or full-page databases) placed directly on a page. */
    public List<ChildDatabase> childDatabases(String pageId) {
        List<ChildDatabase> found = new ArrayList<>();
        String cursor = null;
        do {
            UriComponentsBuilder uri = UriComponentsBuilder.fromUriString(baseUrl)
                    .path("/v1/blocks/{id}/children")
                    .queryParam("page_size", PAGE_SIZE);
            if (cursor != null) {
                uri.queryParam("start_cursor", cursor);
            }
            Map<String, Object> page = get(uri.encode().buildAndExpand(pageId).toUri());
            for (Object result : list(page.get("results"))) {
                Map<String, Object> block = map(result);
                if ("child_database".equals(block.get("type"))) {
                    found.add(new ChildDatabase(String.valueOf(block.get("id")),
                            String.valueOf(map(block.get("child_database")).getOrDefault("title", ""))));
                }
            }
            cursor = nextCursor(page);
        } while (cursor != null);
        return found;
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

    /**
     * Creates a table on a page with the given columns.
     *
     * @param properties Notion property schemas by column name, such as {"Amount": {"number": {...}}}
     * @return the new table's id
     */
    public String createDatabase(String pageId, String title, Map<String, Object> properties) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("parent", Map.of("type", "page_id", "page_id", pageId));
        body.put("title", List.of(Map.of("type", "text", "text", Map.of("content", title))));
        body.put("is_inline", true);
        body.put("initial_data_source", Map.of("properties", properties));
        URI uri = UriComponentsBuilder.fromUriString(baseUrl).path("/v1/databases").build().toUri();
        return String.valueOf(post(uri, body).get("id"));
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
            case 403 -> "The piggyBank connection in Notion is not allowed to do that. Give it the Read content capability "
                    + "(and Insert content to set up the tables).";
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
