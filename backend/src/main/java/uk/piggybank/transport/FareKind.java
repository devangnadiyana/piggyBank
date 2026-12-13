package uk.piggybank.transport;

/** The kinds of bus ticket the calculator understands. */
public enum FareKind {
    /** One trip. */
    SINGLE,
    /** Two trips on the same day, there and back. */
    RETURN,
    /** Any number of trips in one day. */
    DAY,
    /** Any number of trips in seven days. */
    WEEK
}
