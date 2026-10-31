package ci.architectjuniors.kobapay.transmngt.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionEntity;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionType;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransactionRepository extends JpaRepository<TransactionEntity, Long> {

    Page<TransactionEntity> findByWalletIdOrderByCreatedAtDesc(Long walletId, Pageable pageable);

    /** Historique d'un utilisateur : lu dans notre colonne user_id, sans appel à user-wallet-service. */
    Page<TransactionEntity> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    Optional<TransactionEntity> findByReference(UUID reference);

    boolean existsByIdAndUserId(Long id, Long userId);

    boolean existsByReferenceAndUserId(UUID reference, Long userId);

    /** Recherche admin : tout se fait sur nos colonnes (nom du propriétaire copié à la création). */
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
     * Les deux jambes d'un transfert, verrouillées en écriture jusqu'à la fin de la transaction
     * courante : deux annulations simultanées du même transfert se succèdent au lieu de se
     * croiser. C'est notre propre verrou en base, on ne verrouille rien chez user-wallet-service.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM TransactionEntity t WHERE t.transferReference = :transferReference ORDER BY t.id")
    List<TransactionEntity> findAllByTransferReferenceForUpdate(@Param("transferReference") UUID transferReference);

    /** Une annulation (terminée ou en cours) existe déjà pour ce transfert. */
    boolean existsByReversalOfTransferReference(UUID transferReference);

    /** Transaction la plus récente d'un portefeuille (l'id départage deux horodatages identiques). */
    Optional<TransactionEntity> findFirstByWalletIdOrderByCreatedAtDescIdDesc(Long walletId);
}
