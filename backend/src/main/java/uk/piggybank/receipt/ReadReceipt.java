package uk.piggybank.receipt;

import uk.piggybank.money.Money;

import java.time.LocalDate;
import java.util.List;

/**
 * A receipt as read from a photo, before anything is saved.
 *
 * @param storeName   the shop's name as printed, e.g. "TESCO STORES LTD"
 * @param purchasedOn the date printed on it, or null if none could be read
 * @param total       the total paid, as printed
 * @param lines       every line in order, including discounts (negative amounts)
 */
public record ReadReceipt(String storeName, LocalDate purchasedOn, Money total, List<Line> lines) {

    /**
     * @param description as printed: "TESCO SS MLK 4PT"
     * @param productName the product as a shopper would name it: "Tesco Semi Skimmed Milk 4 Pints".
     *                    Empty for lines that are not products, such as discounts and bags.
     */
    public record Line(String description, String productName, int quantity, Money unitPrice, Money lineTotal) {
    }
}
