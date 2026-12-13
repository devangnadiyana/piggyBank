package uk.piggybank.alert;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface AlertRepository extends JpaRepository<Alert, UUID> {

    List<Alert> findTop50ByAccountIdOrderByCreatedAtDesc(UUID accountId);

    /** Has this person already been told about this product recently? */
    boolean existsByAccountIdAndProductIdAndCreatedAtAfter(UUID accountId, UUID productId, Instant after);

    /** Alerts still waiting to be pushed, oldest first, skipping ones that keep failing. */
    List<Alert> findTop100BySentAtIsNullAndAttemptsLessThanOrderByCreatedAt(int attempts);
}
