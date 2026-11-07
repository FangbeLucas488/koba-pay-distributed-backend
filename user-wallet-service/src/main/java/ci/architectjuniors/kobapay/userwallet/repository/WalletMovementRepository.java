package ci.architectjuniors.kobapay.userwallet.repository;

import ci.architectjuniors.kobapay.userwallet.model.entity.WalletMovementEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface WalletMovementRepository extends JpaRepository<WalletMovementEntity, Long> {
    Optional<WalletMovementEntity> findByReference(UUID reference);
}
