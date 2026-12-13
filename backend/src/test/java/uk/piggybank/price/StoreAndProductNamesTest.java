package uk.piggybank.price;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class StoreAndProductNamesTest {

    @Test
    void shopsAreRecognisedHoweverTheReceiptPrintsThem() {
        assertThat(Store.fromName("TESCO STORES LTD")).isEqualTo(Store.TESCO);
        assertThat(Store.fromName("Sainsbury's Local")).isEqualTo(Store.SAINSBURYS);
        assertThat(Store.fromName("Co-operative Food")).isEqualTo(Store.CO_OP);
        assertThat(Store.fromName("CO_OP")).isEqualTo(Store.CO_OP);
        assertThat(Store.fromName("ALDI STORES")).isEqualTo(Store.ALDI);
        assertThat(Store.fromName("M&S Simply Food")).isEqualTo(Store.M_AND_S);
        assertThat(Store.fromName("Marks and Spencer")).isEqualTo(Store.M_AND_S);
        assertThat(Store.fromName("Williams Bakery")).isEqualTo(Store.OTHER);   // "ms" inside a word is not M&S
        assertThat(Store.fromName("Greggs")).isEqualTo(Store.OTHER);
        assertThat(Store.fromName(null)).isEqualTo(Store.OTHER);
    }

    @Test
    void productNamesAreBoiledDownSoTheSameProductMatches() {
        assertThat(Product.normalise("Semi-Skimmed  MILK (4 pints)")).isEqualTo("semi skimmed milk 4 pints");
        assertThat(Product.normalise("  Hovis Granary 800g ")).isEqualTo("hovis granary 800g");
        assertThat(Product.normalise("Fat 2.5% yoghurt")).isEqualTo("fat 2.5% yoghurt");
        assertThat(Product.normalise("!!!")).isEmpty();
    }
}
