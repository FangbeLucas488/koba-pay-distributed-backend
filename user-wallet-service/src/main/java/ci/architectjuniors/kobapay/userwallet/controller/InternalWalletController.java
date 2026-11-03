package ci.architectjuniors.kobapay.userwallet.controller;

import org.springframework.security.access.prepost.PreAuthorize;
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
 * from Swagger) and never reachable with a user JWT: the caller must present a service token issued
 * for exactly the operation, wallet, amount and reference of the request (see {@code ServiceTokenGuard}).
 * Replaying the same reference never moves the balance twice.
 */
@Hidden
@RestController
@RequestMapping("/internal/v1/wallets")
@RequiredArgsConstructor
public class InternalWalletController {

    private final WalletService walletService;

    /** Applies an idempotent credit to the wallet. */
    @PreAuthorize("@serviceTokenGuard.allows(authentication, 'credit', #id, #request)")
    @PostMapping("/{id}/credit")
    public WalletResponse credit(@PathVariable Long id, @Valid @RequestBody WalletMovementRequest request) {
        return walletService.credit(id, request.amount(), request.reference());
    }

    /** Applies an idempotent debit to the wallet. */
    @PreAuthorize("@serviceTokenGuard.allows(authentication, 'debit', #id, #request)")
    @PostMapping("/{id}/debit")
    public WalletResponse debit(@PathVariable Long id, @Valid @RequestBody WalletMovementRequest request) {
        return walletService.debit(id, request.amount(), request.reference());
    }
}
