package uk.piggybank.finance;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface FinanceSyncRepository extends JpaRepository<FinanceSync, UUID> {
}
