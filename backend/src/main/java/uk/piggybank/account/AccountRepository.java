package uk.piggybank.account;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data writes the SQL for these methods from their names: findByEmail becomes
 * "select ... from accounts where email = ?".
 */
public interface AccountRepository extends JpaRepository<Account, UUID> {

    Optional<Account> findByEmail(String email);

    boolean existsByEmail(String email);

    List<Account> findByBriefingEnabledTrue();
}
