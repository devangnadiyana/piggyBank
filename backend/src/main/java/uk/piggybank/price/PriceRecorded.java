package uk.piggybank.price;

import uk.piggybank.money.Money;

import java.time.Instant;
import java.util.UUID;

/**
 * An event: "a new price has been recorded, and this is what the deal detector made of it".
 *
 * PriceService announces it and does not know who is listening. The alert code listens and
 * decides whether anyone should be told. That keeps prices and alerts separate: either can change
 * without touching the other.
 */
public record PriceRecorded(UUID observationId, UUID productId, Store store, Money price,
                            Instant observedAt, DealVerdict verdict) {
}
