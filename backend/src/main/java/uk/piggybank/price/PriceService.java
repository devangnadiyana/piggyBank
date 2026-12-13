package uk.piggybank.price;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uk.piggybank.money.Money;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Records prices from every source and judges each one against its history.
 */
@Service
public class PriceService {

    public record Recorded(PriceObservation observation, DealVerdict verdict) {
    }

    private final PriceObservationRepository observations;
    private final DealDetector detector;
    private final ApplicationEventPublisher events;

    public PriceService(PriceObservationRepository observations, DealDetector detector, ApplicationEventPublisher events) {
        this.observations = observations;
        this.detector = detector;
        this.events = events;
    }

    /**
     * Saves one price, judges it against the same product's recent prices at the same shop, and
     * announces the result (see PriceRecorded) so alerts can go out.
     */
    @Transactional
    public Recorded record(UUID productId, Store store, Money price, Money wasPrice,
                           PriceSource source, Instant observedAt, UUID reportedBy) {
        // History first, then save: the new price must not count as part of its own history.
        List<Money> earlier = historyBefore(productId, store, observedAt, null);
        DealVerdict verdict = detector.judge(price, wasPrice, earlier);

        PriceObservation saved = observations.save(
                new PriceObservation(productId, store, price, wasPrice, source, observedAt, reportedBy));
        events.publishEvent(new PriceRecorded(saved.getId(), productId, store, price, observedAt, verdict));
        return new Recorded(saved, verdict);
    }

    /** The verdict on a price that is already stored, judged against the prices before it. */
    @Transactional(readOnly = true)
    public DealVerdict judge(PriceObservation observation) {
        List<Money> earlier = historyBefore(observation.getProductId(), observation.getStore(),
                observation.getObservedAt(), observation.getId());
        return detector.judge(observation.getPrice(), observation.getWasPrice(), earlier);
    }

    @Transactional(readOnly = true)
    public Optional<PriceObservation> latest(UUID productId) {
        return observations.findFirstByProductIdOrderByObservedAtDesc(productId);
    }

    @Transactional(readOnly = true)
    public List<PriceObservation> history(UUID productId) {
        return observations.findTop50ByProductIdOrderByObservedAtDesc(productId);
    }

    private List<Money> historyBefore(UUID productId, Store store, Instant until, UUID leaveOut) {
        Instant from = until.minus(detector.lookBack());
        return observations.findByProductIdAndStoreAndObservedAtBetween(productId, store, from, until).stream()
                .filter(earlier -> !earlier.getId().equals(leaveOut))
                .map(PriceObservation::getPrice)
                .toList();
    }
}
