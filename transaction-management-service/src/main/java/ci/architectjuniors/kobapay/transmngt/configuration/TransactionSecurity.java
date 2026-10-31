package ci.architectjuniors.kobapay.transmngt.configuration;

import java.util.UUID;

import ci.architectjuniors.kobapay.transmngt.repository.TransactionRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

/**
 * Règles "propriétaire de la transaction". Le propriétaire se lit dans la colonne {@code user_id}
 * de notre propre base : aucun appel à user-wallet-service.
 */
@Component("transactionSecurity")
@RequiredArgsConstructor
public class TransactionSecurity {

    private final TransactionRepository transactionRepository;

    public boolean isOwner(Long transactionId, Authentication authentication) {
        return authentication != null
                && authentication.getPrincipal() instanceof AuthUser user
                && transactionRepository.existsByIdAndUserId(transactionId, user.id());
    }

    public boolean isOwnerByReference(UUID reference, Authentication authentication) {
        return authentication != null
                && authentication.getPrincipal() instanceof AuthUser user
                && transactionRepository.existsByReferenceAndUserId(reference, user.id());
    }
}
