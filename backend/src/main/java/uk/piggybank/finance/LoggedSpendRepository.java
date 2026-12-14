package uk.piggybank.finance;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface LoggedSpendRepository extends JpaRepository<LoggedSpend, UUID> {

    List<LoggedSpend> findByAccountIdAndSpentOnBetween(UUID accountId, LocalDate from, LocalDate to);

    /** Clears one person's copy before a sync writes the fresh one. One DELETE, not one per row. */
    @Modifying
    @Query("delete from LoggedSpend stored where stored.accountId = :accountId")
    int deleteAllFor(@Param("accountId") UUID accountId);
}
