package ci.architectjuniors.kobapay.userwallet.configuration.security;

import ci.architectjuniors.kobapay.common.security.AuthUser;

import ci.architectjuniors.kobapay.userwallet.repository.WalletRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;


import lombok.RequiredArgsConstructor;

@Component("walletSecurity")
@RequiredArgsConstructor
public class WalletSecurity {

    private final WalletRepository walletRepository;

    public boolean isOwner(Long walletId, Authentication authentication) {
        return authentication != null
                && authentication.getPrincipal() instanceof AuthUser user
                && user.id() != null
                && walletRepository.existsByIdAndUserId(walletId, user.id());
    }
}