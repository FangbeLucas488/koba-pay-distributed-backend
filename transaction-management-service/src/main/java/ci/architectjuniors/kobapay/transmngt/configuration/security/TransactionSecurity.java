package ci.architectjuniors.kobapay.transmngt.configuration.security;

import ci.architectjuniors.kobapay.common.security.AuthUser;
import ci.architectjuniors.kobapay.transmngt.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Transaction ownership checks use the {@code user_id} column in this service's database,
 * without calling user-wallet-service.
 */
@Component
@RequiredArgsConstructor
public class TransactionSecurity {

    private final TransactionRepository transactionRepository;

    public boolean isOwner(Long transactionId, Authentication authentication) {
        return authentication != null
                && authentication.getPrincipal() instanceof AuthUser user
                && user.id() != null
                && transactionRepository.existsByIdAndUserId(transactionId, user.id());
    }

    public boolean isOwnerByReference(UUID reference, Authentication authentication) {
        return authentication != null
                && authentication.getPrincipal() instanceof AuthUser user
                && user.id() != null
                && transactionRepository.existsByReferenceAndUserId(reference, user.id());
    }
}
