package uk.piggybank.price;

/** Where a price came from. */
public enum PriceSource {
    /** Read from a receipt someone uploaded: a price somebody actually paid. */
    RECEIPT,
    /** Read from a shop's product web page by the price checker. */
    WEB,
    /** Typed in by a person who saw it on a shelf. */
    MANUAL
}
