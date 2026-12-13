package uk.piggybank.account;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DeviceTokenRepository extends JpaRepository<DeviceToken, UUID> {

    List<DeviceToken> findByAccountId(UUID accountId);

    Optional<DeviceToken> findByToken(String token);

    /** A delete written from a method name needs its own transaction when nobody else started one. */
    @Transactional
    void deleteByTokenIn(Collection<String> tokens);
}
