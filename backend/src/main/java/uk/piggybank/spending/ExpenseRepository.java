package uk.piggybank.spending;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ExpenseRepository extends JpaRepository<Expense, UUID> {

    List<Expense> findByAccountIdAndSpentOnBetweenOrderBySpentOnDesc(UUID accountId, LocalDate from, LocalDate to);

    Optional<Expense> findByIdAndAccountId(UUID id, UUID accountId);
}
