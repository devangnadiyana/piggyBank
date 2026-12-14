package uk.piggybank.finance;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import uk.piggybank.money.Money;
import uk.piggybank.support.Api;
import uk.piggybank.support.IntegrationTest;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The money page end to end. In the tests it is the offline sample page, which belongs to
 * money.owner@piggybank.test (see piggybank-test.properties).
 */
class MoneyPageApiTest extends IntegrationTest {

    private static final byte[] PHOTO = "a pretend photo".getBytes(StandardCharsets.UTF_8);

    private Api owner;

    @BeforeEach
    void readTheMoneyPage() {
        owner = api().signUpOrLogIn("money.owner@piggybank.test");
        // Receipts from earlier runs would change what matches what, so each test starts without any.
        for (Map<String, Object> receipt : owner.getList("/api/receipts").list()) {
            owner.delete("/api/receipts/" + receipt.get("id"));
        }
        assertThat(owner.post("/api/money/sync", Map.of()).status()).isEqualTo(200);
    }

    @Test
    void theOwnerSeesWhereTheirMoneyIsHeading() {
        Api.Reply sync = owner.get("/api/money/sync");
        assertThat(sync.get("connected")).isEqualTo(true);
        assertThat(sync.string("source")).isEqualTo("sample");
        assertThat(sync.get("syncedAt")).isNotNull();

        Api.Reply reply = owner.get("/api/money/outlook");

        assertThat(reply.status()).isEqualTo(200);
        Map<String, Object> outlook = map(reply.get("outlook"));
        Map<String, Object> balances = map(outlook.get("balances"));
        assertThat(balances).containsEntry("known", true).containsEntry("spendable", "348.30").containsEntry("savings", "850.00");
        assertThat(map(outlook.get("spending"))).containsEntry("known", true);
        assertThat(reply.string("summary")).contains("Money to spend: £348.30").contains("Safe to spend until pay on");
        assertThat(reply.string("cutBack")).contains("Cutting Groceries by 25%");
        // In the sample, eating out has crept up over the last four weeks.
        assertThat(list(outlook.get("headsUps"))).anySatisfy(headsUp -> {
            assertThat(headsUp.get("kind")).isEqualTo("RISING");
            assertThat((String) headsUp.get("text")).startsWith("Eating out is up");
        });
    }

    @Test
    void aReceiptAlreadyLoggedOnTheMoneyPageIsCountedOnce() {
        Money before = Money.parse(owner.get("/api/spending/week").string("food"));

        // The sample page has a £6.24 Tesco shop today: the same money as the sample receipt.
        owner.upload("/api/receipts", PHOTO, "image/jpeg");
        assertThat(Money.parse(owner.get("/api/spending/week").string("food"))).isEqualTo(before);

        // A second receipt has no logged twin, so it is new spending.
        owner.upload("/api/receipts", PHOTO, "image/jpeg");
        assertThat(Money.parse(owner.get("/api/spending/week").string("food"))).isEqualTo(before.plus(Money.parse("6.24")));
    }

    @Test
    void howLongMoneyLastsAndWhatIfsWorkOverTheApi() {
        Api.Reply time = owner.get("/api/money/time-to-spend?amount=500");
        assertThat(time.status()).isEqualTo(200);
        assertThat((Integer) time.get("everydayDays")).isPositive();
        assertThat(time.string("summary")).contains("£500.00 lasts about");

        Api.Reply oneOff = owner.get("/api/money/what-if?spend=100.00");
        assertThat(Money.parse(oneOff.string("safeToSpendAfter")))
                .isEqualTo(Money.parse(oneOff.string("safeToSpendBefore")).minus(Money.parse("100.00")));

        Api.Reply cut = owner.get("/api/money/what-if?cut=Eating+out&percent=50");
        assertThat(Money.parse(cut.string("everydayPerWeekAfter")))
                .isLessThan(Money.parse(cut.string("everydayPerWeekBefore")));

        Api.Reply unknown = owner.get("/api/money/what-if?cut=Horses");
        assertThat(unknown.status()).isEqualTo(400);
        assertThat(unknown.string("detail")).startsWith("There is no spending in 'Horses'").contains("Eating out");

        assertThat(owner.get("/api/money/what-if").status()).isEqualTo(400);
        assertThat(owner.get("/api/money/what-if?cut=Fun&percent=150").status()).isEqualTo(400);
        assertThat(owner.get("/api/money/time-to-spend?amount=-5").status()).isEqualTo(400);
    }

    @Test
    void theAgentAnswersMoneyQuestionsWithTheRightTool() {
        assertThat(ask("How long will my money last?", "get_money_outlook")).contains("Safe to spend until pay on");
        assertThat(ask("How long would £500 last?", "time_to_spend")).contains("£500.00 lasts about");
        assertThat(ask("What if I cut eating out by 50%?", "what_if")).contains("Everyday spending goes from");
        assertThat(ask("How can I cut back?", "get_ways_to_cut_back")).contains("Cutting Groceries by 25%");
    }

    @Test
    void theMorningBriefingSaysWhatIsSafeToSpend() {
        assertThat(owner.get("/api/briefing").string("text")).contains("Safe to spend until pay on");
    }

    @Test
    void onlyTheOwnerCanConnectTheMoneyPage() {
        Api someoneElse = newPerson();

        assertThat(someoneElse.post("/api/money/sync", Map.of()).status()).isEqualTo(403);
        assertThat(someoneElse.post("/api/money/notion/setup", Map.of()).status()).isEqualTo(403);
        assertThat(someoneElse.get("/api/money/sync").get("connected")).isEqualTo(false);
        // The sample page is not a Notion page, so there are no tables to create.
        assertThat(owner.post("/api/money/notion/setup", Map.of()).status()).isEqualTo(409);
    }

    @Test
    void someoneWithoutAMoneyPageIsToldWhatToAdd() {
        Api.Reply reply = newPerson().get("/api/money/outlook");

        assertThat(list(map(reply.get("outlook")).get("headsUps")))
                .extracting(headsUp -> headsUp.get("kind"))
                .containsExactly("NO_BALANCES", "NO_SPENDING");
        assertThat(reply.string("summary")).contains("Add your account balances");
    }

    private String ask(String question, String expectedTool) {
        Api.Reply reply = owner.post("/api/agent/chat", Map.of("message", question));
        assertThat(reply.get("toolsUsed")).isEqualTo(List.of(expectedTool));
        return reply.string("reply");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object value) {
        return (Map<String, Object>) value;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> list(Object value) {
        return (List<Map<String, Object>>) value;
    }
}
