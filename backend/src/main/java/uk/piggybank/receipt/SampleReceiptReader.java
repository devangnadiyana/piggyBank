package uk.piggybank.receipt;

import uk.piggybank.money.Money;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/**
 * The offline stand-in for receipt reading: whatever photo arrives, it "reads" the same small
 * Tesco shop, dated today. No key and no cost, so the upload flow can be tried on a laptop and
 * tested without a real photo.
 */
public class SampleReceiptReader implements ReceiptReader {

    private final Clock clock;

    public SampleReceiptReader(Clock clock) {
        this.clock = clock;
    }

    @Override
    public ReadReceipt read(byte[] image, String mediaType) {
        List<ReadReceipt.Line> lines = List.of(
                line("TESCO SS MILK 4PT", "Tesco Semi Skimmed Milk 4 Pints", 1, 145, 145),
                line("HOVIS GRANARY 800G", "Hovis Granary Bread 800g", 1, 160, 160),
                line("BANANAS 5PK", "Bananas 5 Pack", 1, 89, 89),
                line("CLUBCARD PRICE SAVING", "", 1, -20, -20),
                line("FREE RANGE EGGS 6PK", "Free Range Eggs 6 Pack", 2, 125, 250));
        // 145 + 160 + 89 - 20 + 250 = 624
        return new ReadReceipt("TESCO STORES LTD", LocalDate.now(clock), Money.ofPence(624), lines);
    }

    private static ReadReceipt.Line line(String description, String productName, int quantity, long unitPence, long totalPence) {
        return new ReadReceipt.Line(description, productName, quantity, Money.ofPence(unitPence), Money.ofPence(totalPence));
    }
}
