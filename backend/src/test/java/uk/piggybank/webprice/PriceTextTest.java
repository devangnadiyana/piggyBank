package uk.piggybank.webprice;

import org.junit.jupiter.api.Test;
import uk.piggybank.money.Money;

import static org.assertj.core.api.Assertions.assertThat;

class PriceTextTest {

    @Test
    void findsThePriceInWhateverTextAShopPageHasAroundIt() {
        assertThat(PriceText.parse("£1.25")).contains(Money.ofPence(125));
        assertThat(PriceText.parse("Clubcard Price £1.10 (£2.20/kg)")).contains(Money.ofPence(110));
        assertThat(PriceText.parse("£ 2")).contains(Money.ofPence(200));
        assertThat(PriceText.parse("£1,234.50")).contains(Money.ofPence(123450));
        assertThat(PriceText.parse("£1234.50")).contains(Money.ofPence(123450));
        assertThat(PriceText.parse("Only 85p")).contains(Money.ofPence(85));
    }

    @Test
    void textWithoutAPriceGivesNothing() {
        assertThat(PriceText.parse("Out of stock")).isEmpty();
        assertThat(PriceText.parse("2 pack")).isEmpty();
        assertThat(PriceText.parse(null)).isEmpty();
    }
}
