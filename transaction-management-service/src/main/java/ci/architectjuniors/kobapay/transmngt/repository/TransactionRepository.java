package ci.architectjuniors.kobapay.transmngt.repository;

import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionEntity;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionType;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TransactionRepository extends JpaRepository<TransactionEntity, Long> {

    Page<TransactionEntity> findByWalletIdOrderByCreatedAtDesc(Long walletId, Pageable pageable);

    /**
     * Reads a user's history from the local {@code user_id} column without calling user-wallet-service.
     */
    Page<TransactionEntity> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    Optional<TransactionEntity> findByReference(UUID reference);

    boolean existsByIdAndUserId(Long id, Long userId);

    boolean existsByReferenceAndUserId(UUID reference, Long userId);

    /**
     * Searches local columns for admin queries, using the owner name copied at creation.
     */
    @Query("""
            SELECT t FROM TransactionEntity t
            WHERE (:type IS NULL OR t.type = :type)
              AND (:term = ''
                   OR LOWER(CAST(t.reference AS string)) LIKE :term
                   OR LOWER(CONCAT(t.ownerLastName, ' ', t.ownerFirstName)) LIKE :term
                   OR LOWER(CONCAT(t.ownerFirstName, ' ', t.ownerLastName)) LIKE :term)
            """)
    Page<TransactionEntity> search(@Param("type") TransactionType type,
                                   @Param("term") String term,
                                   Pageable pageable);

    /**
     * Locks both transfer legs until the current transaction completes, serializing simultaneous
     * reversals. This lock is local; it does not lock data in user-wallet-service.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM TransactionEntity t WHERE t.transferReference = :transferReference ORDER BY t.id")
    List<TransactionEntity> findAllByTransferReferenceForUpdate(@Param("transferReference") UUID transferReference);

    /**
     * Checks whether a reversal for this transfer is complete or in progress.
     */
    boolean existsByReversalOfTransferReference(UUID transferReference);

    /**
     * Finds the latest transaction for a wallet, using the ID to break timestamp ties.
     */
    Optional<TransactionEntity> findFirstByWalletIdOrderByCreatedAtDescIdDesc(Long walletId);
}
