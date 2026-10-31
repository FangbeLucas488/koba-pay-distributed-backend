package ci.architectjuniors.kobapay.userwallet.repository;

import java.util.Optional;
import java.util.UUID;

import ci.architectjuniors.kobapay.userwallet.model.entity.WalletMovementEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WalletMovementRepository extends JpaRepository<WalletMovementEntity, Long> {

    Optional<WalletMovementEntity> findByReference(UUID reference);
}
