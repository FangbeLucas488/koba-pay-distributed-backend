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
 * API réservée aux autres microservices. Elle n'apparaît pas dans Swagger et n'accepte que les
 * appels portant la clé inter-services (voir {@code InternalApiKeyFilter}) : un jeton JWT
 * d'utilisateur, même ADMIN, ne suffit pas.
 */
@Hidden
@RestController
@RequestMapping("/internal/wallets")
@RequiredArgsConstructor
@PreAuthorize("hasRole('INTERNAL')")
public class InternalWalletController {

    private final InternalWalletService internalWalletService;

    @GetMapping("/{id}")
    public InternalWalletResponse getById(@PathVariable Long id) {
        return internalWalletService.getById(id);
    }

    @GetMapping("/by-user/{userId}")
    public InternalWalletResponse getByUserId(@PathVariable Long userId) {
        return internalWalletService.getByUserId(userId);
    }

    // Query param (et non path variable) : le "+" de "+225..." ne survit pas dans une URL
    @GetMapping("/by-phone")
    public InternalWalletResponse getByPhoneNumber(@RequestParam String phoneNumber) {
        return internalWalletService.getByPhoneNumber(phoneNumber);
    }

    @PostMapping("/{id}/credit")
    public InternalWalletResponse credit(@PathVariable Long id,
            @Valid @RequestBody InternalBalanceChangeRequest request) {
        return internalWalletService.credit(id, request.amount(), request.reference());
    }

    @PostMapping("/{id}/debit")
    public InternalWalletResponse debit(@PathVariable Long id,
            @Valid @RequestBody InternalBalanceChangeRequest request) {
        return internalWalletService.debit(id, request.amount(), request.reference());
    }
}
