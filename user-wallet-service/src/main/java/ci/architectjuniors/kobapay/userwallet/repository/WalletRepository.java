package ci.architectjuniors.kobapay.userwallet.repository;

import ci.architectjuniors.kobapay.userwallet.model.entity.WalletEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;


public interface WalletRepository extends JpaRepository<WalletEntity, Long> {

    Optional<WalletEntity> findByUserId(Long userId);

    boolean existsByIdAndUserId(Long id, Long userId);
    Optional<WalletEntity> findByUserPhoneNumber(String phoneNumber);
    /**
     * Locks the wallets of the given users for update, ordered by wallet id.
     * Always locking in the same order prevents deadlocks between concurrent
     * transfers (A to B and B to A).
     *
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT w FROM WalletEntity w WHERE w.user.id IN :userIds ORDER BY w.id")
    List<WalletEntity> findAllByUserIdInForUpdate(@Param("userIds") Collection<Long> userIds);

    /** Locks the given wallets, ordered by id so concurrent operations never deadlock. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from WalletEntity w where w.id in :walletIds order by w.id")
    List<WalletEntity> findAllByIdInForUpdate(@Param("walletIds") Collection<Long> walletIds);
}