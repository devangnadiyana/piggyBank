package uk.piggybank.transport;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FareProductRepository extends JpaRepository<FareProduct, UUID> {

    List<FareProduct> findByAccountIdOrderByKindAscPriceAsc(UUID accountId);

    Optional<FareProduct> findByIdAndAccountId(UUID id, UUID accountId);
}
