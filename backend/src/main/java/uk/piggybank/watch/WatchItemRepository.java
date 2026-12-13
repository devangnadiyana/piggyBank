package uk.piggybank.watch;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WatchItemRepository extends JpaRepository<WatchItem, UUID> {

    List<WatchItem> findByAccountIdOrderByCreatedAt(UUID accountId);

    /** Everyone watching one product: who to tell when its price moves. */
    List<WatchItem> findByProductId(UUID productId);

    Optional<WatchItem> findByAccountIdAndProductId(UUID accountId, UUID productId);

    /** Asking with the account id as well means one person can never reach another's item. */
    Optional<WatchItem> findByIdAndAccountId(UUID id, UUID accountId);

    /** Every product at least one person watches: what the price checker looks up. */
    @Query("select distinct w.productId from WatchItem w")
    List<UUID> findWatchedProductIds();
}
