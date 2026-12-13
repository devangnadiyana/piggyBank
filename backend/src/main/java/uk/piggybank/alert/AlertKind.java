package uk.piggybank.alert;

public enum AlertKind {
    /** A watched product is well below its usual price. */
    PRICE_DROP,
    /** A watched product reached the target price its watcher set. */
    TARGET_REACHED,
    /** The morning briefing. */
    BRIEFING
}
