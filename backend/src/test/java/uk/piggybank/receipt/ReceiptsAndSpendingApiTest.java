package uk.piggybank.receipt;

import org.junit.jupiter.api.Test;
import uk.piggybank.support.Api;
import uk.piggybank.support.IntegrationTest;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Receipts and spending end to end. Offline, every photo is "read" as the same small Tesco shop
 * (SampleReceiptReader), dated today, totalling £6.24.
 */
class ReceiptsAndSpendingApiTest extends IntegrationTest {

    private static final byte[] PHOTO = "a pretend photo".getBytes(StandardCharsets.UTF_8);

    @Test
    void anUploadedReceiptIsSavedLineByLineAndItsPricesJoinTheSharedHistory() {
        Api shopper = newPerson();

        Api.Reply receipt = shopper.upload("/api/receipts", PHOTO, "image/jpeg");

        assertThat(receipt.status()).isEqualTo(201);
        assertThat(receipt.string("store")).isEqualTo("Tesco");
        assertThat(receipt.string("storeName")).isEqualTo("TESCO STORES LTD");
        assertThat(receipt.string("total")).isEqualTo("6.24");
        assertThat(receipt.get("linesMatchTotal")).isEqualTo(true);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> lines = (List<Map<String, Object>>) receipt.get("lines");
        assertThat(lines).hasSize(5);
        assertThat(lines.get(3)).containsEntry("description", "CLUBCARD PRICE SAVING").containsEntry("lineTotal", "-0.20");
        assertThat(lines.get(3).get("productId")).isNull();       // a discount is not a product
        assertThat(lines.get(4)).containsEntry("quantity", 2).containsEntry("lineTotal", "2.50");
        assertThat(lines.get(4).get("productId")).isNotNull();

        // The bread on the receipt is now a product with a price anyone can see.
        List<Map<String, Object>> found = shopper.getList("/api/products?query=hovis+granary").list();
        assertThat(found).anySatisfy(product -> {
            assertThat(product.get("name")).isEqualTo("Hovis Granary Bread 800g");
            @SuppressWarnings("unchecked")
            Map<String, Object> latest = (Map<String, Object>) product.get("latestPrice");
            assertThat(latest).containsEntry("price", "1.60").containsEntry("store", "Tesco");
        });
    }

    @Test
    void aReceiptBelongsToItsOwnerAlone() {
        Api owner = newPerson();
        Api stranger = newPerson();
        String id = owner.upload("/api/receipts", PHOTO, "image/png").string("id");

        assertThat(stranger.get("/api/receipts/" + id).status()).isEqualTo(404);
        assertThat(stranger.delete("/api/receipts/" + id).status()).isEqualTo(404);
        assertThat(stranger.getList("/api/receipts").list()).isEmpty();

        assertThat(owner.getList("/api/receipts").list()).hasSize(1);
        assertThat(owner.delete("/api/receipts/" + id).status()).isEqualTo(204);
        assertThat(owner.get("/api/receipts/" + id).status()).isEqualTo(404);
    }

    @Test
    void onlyPhotosAreAccepted() {
        Api shopper = newPerson();

        assertThat(shopper.upload("/api/receipts", PHOTO, "application/pdf").status()).isEqualTo(415);
        assertThat(shopper.upload("/api/receipts", new byte[0], "image/jpeg").status()).isEqualTo(400);
    }

    @Test
    void theWeekAddsUpReceiptsAndTypedInSpendingAgainstTheFoodBudget() {
        Api shopper = newPerson();
        shopper.put("/api/me/budget", Map.of("weeklyFoodBudget", "60.00"));
        shopper.upload("/api/receipts", PHOTO, "image/jpeg");                                            // £6.24 food
        shopper.post("/api/expenses", Map.of("category", "FOOD", "description", "Meal deal", "amount", "3.50"));
        shopper.post("/api/expenses", Map.of("category", "TRANSPORT", "description", "Bus", "amount", "2.00"));

        Api.Reply week = shopper.get("/api/spending/week");

        assertThat(week.status()).isEqualTo(200);
        assertThat(week.string("food")).isEqualTo("9.74");
        assertThat(week.string("transport")).isEqualTo("2.00");
        assertThat(week.string("other")).isEqualTo("0.00");
        assertThat(week.string("total")).isEqualTo("11.74");
        assertThat(week.string("foodBudget")).isEqualTo("60.00");
        assertThat(week.string("foodLeft")).isEqualTo("50.26");
        assertThat((Integer) week.get("daysLeft")).isBetween(1, 7);
        assertThat(week.string("summary")).contains("£9.74 spent on food of the £60.00 budget, £50.26 left");
    }

    @Test
    void typedInSpendingCanBeListedAndDeletedByItsOwnerOnly() {
        Api shopper = newPerson();
        String id = shopper.post("/api/expenses", Map.of("category", "OTHER", "description", "Haircut", "amount", "12.00"))
                .string("id");

        assertThat(shopper.getList("/api/expenses").list()).singleElement()
                .satisfies(expense -> assertThat(expense.get("amount")).isEqualTo("12.00"));
        assertThat(newPerson().delete("/api/expenses/" + id).status()).isEqualTo(404);
        assertThat(shopper.delete("/api/expenses/" + id).status()).isEqualTo(204);
        assertThat(shopper.getList("/api/expenses").list()).isEmpty();
    }

    @Test
    void badSpendingIsRefused() {
        Api shopper = newPerson();

        assertThat(shopper.post("/api/expenses", Map.of("category", "FOOD", "description", "Lunch", "amount", "-3")).status())
                .isEqualTo(400);
        assertThat(shopper.post("/api/expenses", Map.of("category", "HOLIDAY", "description", "Trip", "amount", "3")).status())
                .isEqualTo(400);
    }
}
