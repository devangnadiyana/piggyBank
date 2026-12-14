package uk.piggybank.finance.notion;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NotionIdsTest {

    private static final String ID = "1a2b3c4d-5e6f-47a8-b9c0-d1e2f3a4b5c6";

    @Test
    void aPageLinkAnIdOrAUuidAllGiveTheSameId() {
        assertThat(NotionIds.parse("https://www.notion.so/piggyBank-Money-1a2b3c4d5e6f47a8b9c0d1e2f3a4b5c6?pvs=4")).isEqualTo(ID);
        assertThat(NotionIds.parse("https://app.notion.com/p/piggyBank-Money-1a2b3c4d5e6f47a8b9c0d1e2f3a4b5c6")).isEqualTo(ID);
        assertThat(NotionIds.parse("1A2B3C4D5E6F47A8B9C0D1E2F3A4B5C6")).isEqualTo(ID);
        assertThat(NotionIds.parse(" " + ID + " ")).isEqualTo(ID);
    }

    @Test
    void anythingElseIsRefused() {
        assertThatThrownBy(() -> NotionIds.parse("https://www.notion.so/my-page")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> NotionIds.parse(null)).isInstanceOf(IllegalArgumentException.class);
    }
}
