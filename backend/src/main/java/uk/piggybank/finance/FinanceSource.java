package uk.piggybank.finance;

import java.util.List;

/**
 * Where a person's money picture comes from. The real one is their Notion money page
 * ({@link uk.piggybank.finance.notion.NotionFinanceSource}); offline it is a made-up sample
 * ({@link SampleFinanceSource}), so the app and its tests run with no Notion account.
 *
 * Sources are only ever read. piggyBank never changes anyone's money records.
 */
public interface FinanceSource {

    /** "Notion" or "sample", shown in the app so it is clear where the numbers came from. */
    String name();

    /** Reads everything. Throws {@link FinanceSourceException} with a plain reason when it cannot. */
    FinanceSnapshot read();

    /**
     * Creates the tables piggyBank reads, where the source supports it, and leaves existing ones
     * alone.
     *
     * @return the names of the tables that were created
     */
    default List<String> setUp() {
        throw new FinanceSourceException("There is nothing to set up: " + name() + " is not a Notion page.");
    }

    /** No source configured: nothing to read. */
    FinanceSource NONE = new FinanceSource() {
        @Override
        public String name() {
            return "none";
        }

        @Override
        public FinanceSnapshot read() {
            throw new FinanceSourceException("No money page is connected. Set NOTION_TOKEN and NOTION_PAGE to connect one.");
        }
    };
}
