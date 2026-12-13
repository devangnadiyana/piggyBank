package uk.piggybank.price;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductRepository extends JpaRepository<Product, UUID> {

    Optional<Product> findByNormalisedName(String normalisedName);

    /** "where normalised_name like '%milk%'": the search box. */
    List<Product> findTop20ByNormalisedNameContainingOrderByNormalisedName(String fragment);

    /**
     * Adds the product unless one with the same normalised name is already there.
     *
     * "on conflict do nothing" is PostgreSQL's way of saying "if the unique column already has this
     * value, skip quietly". Two requests adding the same new product at the same instant both
     * succeed, and only one row is made. Plain JPA would throw for the second one instead.
     */
    @Transactional
    @Modifying
    @Query(value = """
            insert into products (id, name, normalised_name, created_at)
            values (:id, :name, :normalisedName, :createdAt)
            on conflict (normalised_name) do nothing""", nativeQuery = true)
    int insertIfAbsent(@Param("id") UUID id,
                       @Param("name") String name,
                       @Param("normalisedName") String normalisedName,
                       @Param("createdAt") Instant createdAt);
}
