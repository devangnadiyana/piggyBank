package uk.piggybank.price;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PriceObservationRepository extends JpaRepository<PriceObservation, UUID> {

    /** The prices of one product at one shop seen in a time window: the deal detector's history. */
    List<PriceObservation> findByProductIdAndStoreAndObservedAtBetween(UUID productId, Store store, Instant from, Instant to);

    /** The newest price of a product at any shop. */
    Optional<PriceObservation> findFirstByProductIdOrderByObservedAtDesc(UUID productId);

    /** The most recent prices of a product, newest first, for the price history screen. */
    List<PriceObservation> findTop50ByProductIdOrderByObservedAtDesc(UUID productId);
}
