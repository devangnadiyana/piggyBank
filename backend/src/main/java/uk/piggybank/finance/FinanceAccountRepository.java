package uk.piggybank.finance;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface FinanceAccountRepository extends JpaRepository<FinanceAccount, UUID> {

    List<FinanceAccount> findByAccountIdOrderByName(UUID accountId);

    /** Clears one person's copy before a sync writes the fresh one. One DELETE, not one per row. */
    @Modifying
    @Query("delete from FinanceAccount stored where stored.accountId = :accountId")
    int deleteAllFor(@Param("accountId") UUID accountId);
}
