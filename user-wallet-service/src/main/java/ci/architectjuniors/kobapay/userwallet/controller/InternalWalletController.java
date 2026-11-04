package ci.architectjuniors.kobapay.userwallet.controller;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import ci.architectjuniors.kobapay.userwallet.model.dto.wallet.WalletMovementRequest;
import ci.architectjuniors.kobapay.userwallet.model.dto.wallet.WalletResponse;
import ci.architectjuniors.kobapay.userwallet.service.wallet.WalletService;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * Balance movements requested by transaction-management-service. Never part of the public API (hidden
 * from Swagger) and never reachable with a user JWT: the caller must present an OAuth2 access token from
 * auth-server whose scope matches the route ({@code wallet:credit} or {@code wallet:debit}), see
 * {@code InternalSecurityConfig}. Replaying the same reference never moves the balance twice.
 */
@Hidden
@RestController
@RequestMapping("/internal/v1/wallets")
@RequiredArgsConstructor
public class InternalWalletController {

    private final WalletService walletService;

    /** Applies an idempotent credit to the wallet. */
    @PostMapping("/{id}/credit")
    public WalletResponse credit(@PathVariable Long id, @Valid @RequestBody WalletMovementRequest request) {
        return walletService.credit(id, request.amount(), request.reference());
    }

    /** Applies an idempotent debit to the wallet. */
    @PostMapping("/{id}/debit")
    public WalletResponse debit(@PathVariable Long id, @Valid @RequestBody WalletMovementRequest request) {
        return walletService.debit(id, request.amount(), request.reference());
    }
}
