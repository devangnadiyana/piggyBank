package uk.piggybank.finance.notion;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import uk.piggybank.finance.Direction;
import uk.piggybank.finance.FinanceAccountKind;
import uk.piggybank.finance.FinanceSnapshot;
import uk.piggybank.finance.FinanceSourceException;
import uk.piggybank.finance.Frequency;
import uk.piggybank.money.Money;
import uk.piggybank.support.PretendServer;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** NotionFinanceSource against a pretend Notion API on this machine, answering as the real one does. */
class NotionFinanceSourceTest {

    private static final String PAGE = "11111111-2222-3333-4444-555555555555";
    private static final String CHILDREN = "/v1/blocks/" + PAGE + "/children";

    private PretendServer notion;
    private NotionFinanceSource source;

    @BeforeEach
    void start() throws IOException {
        notion = new PretendServer();
        Clock clock = Clock.fixed(Instant.parse("2026-12-14T10:00:00Z"), ZoneOffset.UTC);
        source = new NotionFinanceSource(new NotionClient(RestClient.create(), notion.url(), "secret-token", "2026-03-11"), PAGE, clock);
    }

    @AfterEach
    void stop() {
        notion.close();
    }

    @Test
    void itReadsEveryTableOnTheMoneyPageAndSaysWhatItLeftOut() {
        notion.willAnswer(CHILDREN, 200, "application/json", """
                {"object": "list", "has_more": false, "next_cursor": null, "results": [
                  {"object": "block", "id": "db-accounts", "type": "child_database", "child_database": {"title": "Accounts"}},
                  {"object": "block", "id": "p1", "type": "paragraph", "paragraph": {"rich_text": []}},
                  {"object": "block", "id": "db-spending", "type": "child_database", "child_database": {"title": "Spending"}},
                  {"object": "block", "id": "db-bills", "type": "child_database", "child_database": {"title": "Pay & bills"}}
                ]}""");
        database("db-accounts", "ds-accounts");
        database("db-spending", "ds-spending");
        database("db-bills", "ds-bills");
        notion.willAnswer("/v1/data_sources/ds-accounts/query", 200, "application/json", list(false, null,
                row("acc-1", "Everyday account", "\"Type\": " + select("Current") + ", \"Balance\": " + number("412.6")),
                row("acc-2", "Credit card", "\"Type\": " + select("Credit card") + ", \"Balance\": " + number("-64.3")),
                row("acc-3", "Broken", "\"Type\": " + select("Current") + ", \"Balance\": {\"type\": \"number\", \"number\": null}")));
        notion.willAnswerInTurn("/v1/data_sources/ds-spending/query",
                list(true, "cursor-2",
                        row("sp-1", "Tesco", "\"Amount\": " + number("6.24") + ", \"Date\": " + date("2026-12-13") + ", \"Category\": " + select("Groceries"))),
                list(false, null,
                        row("sp-2", "Refund", "\"Amount\": " + number("-5") + ", \"Date\": " + date("2026-12-12") + ", \"Category\": " + select("Shopping")),
                        row("sp-3", "Lunch", "\"Amount\": " + number("4.5") + ", \"Category\": " + select("Eating out"))));
        notion.willAnswer("/v1/data_sources/ds-bills/query", 200, "application/json", list(false, null,
                row("rg-1", "Rent", "\"Amount\": " + number("575") + ", \"In or out\": " + select("Out") + ", \"Every\": "
                        + select("Month") + ", \"Next date\": " + date("2027-01-01")),
                row("rg-2", "Pay", "\"Amount\": " + number("1450") + ", \"In or out\": " + select("In") + ", \"Every\": "
                        + select("Month") + ", \"Next date\": " + date("2026-12-28")),
                row("rg-3", "Window cleaner", "\"Amount\": " + number("10") + ", \"In or out\": " + select("Out")
                        + ", \"Every\": " + select("Sometimes") + ", \"Next date\": " + date("2026-12-20"))));

        FinanceSnapshot snapshot = source.read();

        assertThat(snapshot.accounts()).containsExactly(
                new FinanceSnapshot.AccountRow("acc-1", "Everyday account", FinanceAccountKind.CURRENT, Money.parse("412.60"),
                        Instant.parse("2026-12-13T09:00:00Z")),
                new FinanceSnapshot.AccountRow("acc-2", "Credit card", FinanceAccountKind.CREDIT_CARD, Money.parse("64.30"),
                        Instant.parse("2026-12-13T09:00:00Z")));
        assertThat(snapshot.spends()).containsExactly(
                new FinanceSnapshot.SpendRow("sp-1", "Tesco", Money.parse("6.24"), LocalDate.of(2026, 12, 13), "Groceries"),
                new FinanceSnapshot.SpendRow("sp-2", "Refund", Money.parse("-5.00"), LocalDate.of(2026, 12, 12), "Shopping"),
                // No date: it counts on the day it was added to Notion.
                new FinanceSnapshot.SpendRow("sp-3", "Lunch", Money.parse("4.50"), LocalDate.of(2026, 12, 1), "Eating out"));
        assertThat(snapshot.regulars()).containsExactly(
                new FinanceSnapshot.RegularRow("rg-1", "Rent", Money.parse("575.00"), Direction.OUT, Frequency.MONTH, LocalDate.of(2027, 1, 1)),
                new FinanceSnapshot.RegularRow("rg-2", "Pay", Money.parse("1450.00"), Direction.IN, Frequency.MONTH, LocalDate.of(2026, 12, 28)));
        assertThat(snapshot.goals()).isEmpty();
        assertThat(snapshot.problems()).containsExactly(
                "There is no 'Savings goals' table on the money page, so piggyBank has no goals.",
                "Accounts: 'Broken' has no balance, so it was left out.",
                "Pay and bills: 'Window cleaner' needs Every (Week, 2 weeks, 4 weeks, Month or Year), so it was left out.");

        // The second page of spending was asked for with Notion's cursor.
        assertThat(notion.bodiesSentTo("/v1/data_sources/ds-spending/query")).hasSize(2)
                .last().satisfies(body -> assertThat(body).contains("\"start_cursor\":\"cursor-2\""));
        assertThat(notion.header("Authorization")).isEqualTo("Bearer secret-token");
        assertThat(notion.header("Notion-Version")).isEqualTo("2026-03-11");
    }

    @Test
    void tablesInsideColumnsAndTogglesAreFoundButSubPagesAreLeftAlone() {
        notion.willAnswer(CHILDREN, 200, "application/json", blocks(
                block("cols", "column_list", true),
                block("sub-page", "child_page", true),
                block("tog", "toggle", true),
                block("empty-toggle", "toggle", false)));
        notion.willAnswer("/v1/blocks/cols/children", 200, "application/json", blocks(
                block("col-1", "column", true),
                block("col-2", "column", true)));
        notion.willAnswer("/v1/blocks/col-1/children", 200, "application/json", blocks(table("db-accounts", "Accounts")));
        notion.willAnswer("/v1/blocks/col-2/children", 200, "application/json", blocks(table("db-spending", "Spending")));
        notion.willAnswer("/v1/blocks/tog/children", 200, "application/json", blocks(table("db-goals", "Savings goals")));
        database("db-accounts", "ds-accounts");
        database("db-spending", "ds-spending");
        database("db-goals", "ds-goals");
        notion.willAnswer("/v1/data_sources/ds-accounts/query", 200, "application/json", list(false, null,
                row("acc-1", "Everyday account", "\"Type\": " + select("Current") + ", \"Balance\": " + number("100"))));
        notion.willAnswer("/v1/data_sources/ds-spending/query", 200, "application/json", list(false, null));
        notion.willAnswer("/v1/data_sources/ds-goals/query", 200, "application/json", list(false, null));

        FinanceSnapshot snapshot = source.read();

        assertThat(snapshot.accounts()).extracting(FinanceSnapshot.AccountRow::name).containsExactly("Everyday account");
        assertThat(snapshot.problems()).containsExactly(
                "There is no 'Pay and bills' table on the money page, so piggyBank has no regular payments.");
        assertThat(notion.calls("/v1/blocks/sub-page/children")).isZero();
        assertThat(notion.calls("/v1/blocks/empty-toggle/children")).isZero();
    }

    @Test
    void piggyBankOnlyEverAsksNotionToReadNeverToChangeAnything() {
        notion.willAnswer(CHILDREN, 200, "application/json", blocks(table("db-accounts", "Accounts")));
        database("db-accounts", "ds-accounts");
        notion.willAnswer("/v1/data_sources/ds-accounts/query", 200, "application/json", list(false, null));

        source.read();

        // Find the tables, look up the table's data source, query its rows: three reads and nothing else.
        assertThat(notion.calls(CHILDREN)).isEqualTo(1);
        assertThat(notion.calls("/v1/databases/db-accounts")).isEqualTo(1);
        assertThat(notion.calls("/v1/data_sources/ds-accounts/query")).isEqualTo(1);
        assertThat(notion.calls()).as("calls of any kind").isEqualTo(3);
    }

    @Test
    void aRefusedTokenAndAnUnsharedPageAreExplainedInPlainWords() {
        notion.willAnswer(CHILDREN, 401, "application/json", "{\"object\": \"error\", \"status\": 401, \"code\": \"unauthorized\"}");
        assertThatThrownBy(source::read).isInstanceOf(FinanceSourceException.class)
                .hasMessageContaining("Notion did not accept the token");

        notion.willAnswer(CHILDREN, 404, "application/json", "{\"object\": \"error\", \"status\": 404, \"code\": \"object_not_found\"}");
        assertThatThrownBy(source::read).isInstanceOf(FinanceSourceException.class)
                .hasMessageContaining("Share the page with your piggyBank connection");

        notion.close();
        assertThatThrownBy(source::read).isInstanceOf(FinanceSourceException.class)
                .hasMessageStartingWith("Could not reach Notion");
    }

    private static String blocks(String... blocks) {
        return "{\"object\": \"list\", \"type\": \"block\", \"has_more\": false, \"next_cursor\": null, \"results\": ["
                + String.join(",", blocks) + "]}";
    }

    private static String block(String id, String type, boolean hasChildren) {
        return "{\"object\": \"block\", \"id\": \"" + id + "\", \"type\": \"" + type + "\", \"has_children\": " + hasChildren
                + ", \"" + type + "\": {}}";
    }

    private static String table(String id, String title) {
        return "{\"object\": \"block\", \"id\": \"" + id + "\", \"type\": \"child_database\", \"has_children\": false, "
                + "\"child_database\": {\"title\": \"" + title + "\"}}";
    }

    private void database(String databaseId, String dataSourceId) {
        notion.willAnswer("/v1/databases/" + databaseId, 200, "application/json",
                "{\"object\": \"database\", \"id\": \"" + databaseId + "\", \"data_sources\": [{\"id\": \"" + dataSourceId + "\", \"name\": \"x\"}]}");
    }

    private static String list(boolean hasMore, String nextCursor, String... rows) {
        return "{\"object\": \"list\", \"type\": \"page_or_data_source\", \"has_more\": " + hasMore + ", \"next_cursor\": "
                + (nextCursor == null ? "null" : "\"" + nextCursor + "\"") + ", \"results\": [" + String.join(",", rows) + "]}";
    }

    private static String row(String id, String title, String otherColumns) {
        return "{\"object\": \"page\", \"id\": \"" + id + "\", \"created_time\": \"2026-12-01T08:00:00.000Z\", "
                + "\"last_edited_time\": \"2026-12-13T09:00:00.000Z\", \"properties\": {"
                + "\"Name\": {\"id\": \"title\", \"type\": \"title\", \"title\": [{\"type\": \"text\", \"plain_text\": \"" + title + "\"}]}, "
                + otherColumns + "}}";
    }

    private static String select(String name) {
        return "{\"type\": \"select\", \"select\": {\"id\": \"o\", \"name\": \"" + name + "\", \"color\": \"blue\"}}";
    }

    private static String number(String value) {
        return "{\"type\": \"number\", \"number\": " + value + "}";
    }

    private static String date(String day) {
        return "{\"type\": \"date\", \"date\": {\"start\": \"" + day + "\", \"end\": null, \"time_zone\": null}}";
    }
}
