package ci.architectjuniors.kobapay.userwallet.controller;

import java.util.UUID;

import ci.architectjuniors.kobapay.userwallet.model.dto.InternalBalanceChangeRequest;
import ci.architectjuniors.kobapay.userwallet.model.dto.InternalWalletResponse;
import ci.architectjuniors.kobapay.userwallet.service.InternalWalletService;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Internal wallet API for trusted services. It is hidden from Swagger and requires the shared
 * service key; a user JWT alone does not grant access.
 */
@Hidden
@RestController
@RequestMapping("/internal/wallets")
@RequiredArgsConstructor
@PreAuthorize("hasRole('INTERNAL')")
public class InternalWalletController {

    private final InternalWalletService internalWalletService;

    /** Returns a wallet by its ID for an internal service. */
    @GetMapping("/{id}")
    public InternalWalletResponse getById(@PathVariable Long id) {
        return internalWalletService.getById(id);
    }

    /** Returns the wallet associated with a user ID. */
    @GetMapping("/by-user/{userId}")
    public InternalWalletResponse getByUserId(@PathVariable Long userId) {
        return internalWalletService.getByUserId(userId);
    }

    // Use a query parameter so the "+" in an international phone number is preserved.
    /** Returns the wallet associated with a phone number. */
    @GetMapping("/by-phone")
    public InternalWalletResponse getByPhoneNumber(@RequestParam String phoneNumber) {
        return internalWalletService.getByPhoneNumber(phoneNumber);
    }

    /** Applies an idempotent credit to the wallet. */
    @PostMapping("/{id}/credit")
    public InternalWalletResponse credit(@PathVariable Long id,
            @Valid @RequestBody InternalBalanceChangeRequest request) {
        return internalWalletService.credit(id, request.amount(), request.reference());
    }

    /** Applies an idempotent debit to the wallet. */
    @PostMapping("/{id}/debit")
    public InternalWalletResponse debit(@PathVariable Long id,
            @Valid @RequestBody InternalBalanceChangeRequest request) {
        return internalWalletService.debit(id, request.amount(), request.reference());
    }
}
