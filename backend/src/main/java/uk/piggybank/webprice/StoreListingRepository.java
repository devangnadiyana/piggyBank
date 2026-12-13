package uk.piggybank.webprice;

import org.springframework.data.jpa.repository.JpaRepository;
import uk.piggybank.price.Store;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StoreListingRepository extends JpaRepository<StoreListing, UUID> {

    List<StoreListing> findByProductIdIn(Collection<UUID> productIds);

    Optional<StoreListing> findByProductIdAndStore(UUID productId, Store store);
}
