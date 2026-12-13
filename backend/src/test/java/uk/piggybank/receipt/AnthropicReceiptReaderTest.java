package uk.piggybank.receipt;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;
import uk.piggybank.ai.AiAllowance;
import uk.piggybank.ai.AnthropicMessages;
import uk.piggybank.money.Money;
import uk.piggybank.support.PretendServer;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AnthropicReceiptReaderTest {

    private PretendServer anthropic;
    private AnthropicReceiptReader reader;

    @BeforeEach
    void start() throws IOException {
        anthropic = new PretendServer();
        reader = new AnthropicReceiptReader(new AnthropicMessages(RestClient.create(), anthropic.url(), "test-key",
                new AiAllowance(0, Clock.systemUTC())), "test-model");
    }

    @AfterEach
    void stop() {
        anthropic.close();
    }

    @Test
    void itSendsThePhotoAndForcesTheRecordReceiptToolThenReadsItsInputsBack() {
        anthropic.willAnswer(200, "application/json", """
                {"stop_reason":"tool_use","content":[{"type":"tool_use","id":"toolu_1","name":"record_receipt","input":{
                  "store_name":"TESCO STORES LTD","purchased_on":"2026-12-11","total_pence":285,
                  "lines":[
                    {"description":"TESCO SS MLK 4PT","product_name":"Tesco Semi Skimmed Milk 4 Pints","quantity":1,"unit_price_pence":145,"line_total_pence":145},
                    {"description":"BANANAS","product_name":"Bananas 5 Pack","quantity":2,"unit_price_pence":80,"line_total_pence":160},
                    {"description":"CLUBCARD SAVING","product_name":"","quantity":1,"unit_price_pence":-20,"line_total_pence":-20}]}}]}""");
        byte[] photo = "pretend jpeg".getBytes(StandardCharsets.UTF_8);

        ReadReceipt receipt = reader.read(photo, "image/jpeg");

        assertThat(receipt.storeName()).isEqualTo("TESCO STORES LTD");
        assertThat(receipt.purchasedOn()).isEqualTo(LocalDate.of(2026, 12, 11));
        assertThat(receipt.total()).isEqualTo(Money.ofPence(285));
        assertThat(receipt.lines()).hasSize(3);
        assertThat(receipt.lines().get(1)).isEqualTo(new ReadReceipt.Line("BANANAS", "Bananas 5 Pack", 2,
                Money.ofPence(80), Money.ofPence(160)));
        assertThat(receipt.lines().get(2).lineTotal()).isEqualTo(Money.ofPence(-20));
        assertThat(receipt.lines().get(2).productName()).isEmpty();

        String sent = anthropic.bodyAsText();
        assertThat(sent)
                .contains("\"type\":\"image\"")
                .contains("\"media_type\":\"image/jpeg\"")
                .contains("\"data\":\"" + Base64.getEncoder().encodeToString(photo) + "\"");
        // The order of keys inside a JSON object carries no meaning, so this part is read as JSON
        // rather than matched as text.
        Map<?, ?> request = JsonMapper.shared().readValue(sent, Map.class);
        assertThat(request.get("tool_choice")).isEqualTo(Map.of("type", "tool", "name", "record_receipt"));
    }

    @Test
    void oddlyTypedOrMissingValuesAreTolerated() {
        ReadReceipt receipt = AnthropicReceiptReader.parse(Map.of(
                "store_name", "Aldi",
                "purchased_on", "not a date",
                "total_pence", 99.0,
                "lines", List.of(Map.of("description", "Milk", "unit_price_pence", 99, "line_total_pence", 99L))));

        assertThat(receipt.purchasedOn()).isNull();
        assertThat(receipt.total()).isEqualTo(Money.ofPence(99));
        assertThat(receipt.lines()).singleElement().satisfies(line -> {
            assertThat(line.quantity()).isEqualTo(1);
            assertThat(line.productName()).isEmpty();
        });
    }

    @Test
    void anAnswerWithoutTheToolCallIsA502() {
        anthropic.willAnswer(200, "application/json", """
                {"stop_reason":"end_turn","content":[{"type":"text","text":"I cannot read that."}]}""");

        assertThatThrownBy(() -> reader.read(new byte[]{1}, "image/png"))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        refused -> assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY));
    }
}
