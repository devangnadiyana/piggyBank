package uk.piggybank.finance;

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
