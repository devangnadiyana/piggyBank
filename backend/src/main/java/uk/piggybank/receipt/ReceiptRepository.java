package uk.piggybank.receipt;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReceiptRepository extends JpaRepository<Receipt, UUID> {

    /** Asking with the account id as well means one person can never open another's receipt. */
    Optional<Receipt> findByIdAndAccountId(UUID id, UUID accountId);

    List<Receipt> findByAccountIdAndPurchasedOnBetweenOrderByPurchasedOnDesc(UUID accountId, LocalDate from, LocalDate to);
}
