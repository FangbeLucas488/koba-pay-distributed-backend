package ci.architectjuniors.kobapay.userwallet.controller;

import ci.architectjuniors.kobapay.common.exception.ApiError;
import ci.architectjuniors.kobapay.common.dto.PageResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.wallet.WalletBalanceResponse;
import ci.architectjuniors.kobapay.userwallet.model.dto.wallet.WalletResponse;
import ci.architectjuniors.kobapay.userwallet.service.wallet.WalletService;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/wallets")
@RequiredArgsConstructor
@Tag(name = "Wallets", description = "Wallets and balances")
public class WalletController {

        private final WalletService walletService;

        /** Returns a paginated list of wallets for administrators. */
        @Operation(summary = "List wallets", description = "Paginated list of wallets.")
        @ApiResponse(responseCode = "200", description = "Page of wallets")
        @PreAuthorize("hasRole('ADMIN')")
        @GetMapping
        public PageResponse<WalletResponse> findAll(
                @ParameterObject @PageableDefault(size = 20, sort = "id") Pageable pageable) {
                return walletService.findAll(pageable);
        }

        /** Returns a wallet to its owner or an administrator. */
        @Operation(summary = "Retrieve a wallet")
        @ApiResponses({
                @ApiResponse(responseCode = "200", description = "Wallet found", content = @Content(schema = @Schema(implementation = WalletResponse.class))),
                @ApiResponse(responseCode = "404", description = "Wallet not found", content = @Content(schema = @Schema(implementation = ApiError.class)))
        })
        @PreAuthorize("hasRole('ADMIN') or @walletSecurity.isOwner(#id, authentication)")
        @GetMapping("/{id}")
        public WalletResponse getById(@PathVariable Long id) {
                return walletService.getById(id);
        }

        /** Returns the wallet belonging to the specified user. */
        @Operation(summary = "Retrieve a user's wallet")
        @ApiResponses({
                @ApiResponse(responseCode = "200", description = "Wallet found", content = @Content(schema = @Schema(implementation = WalletResponse.class))),
                @ApiResponse(responseCode = "404", description = "No wallet found for this user", content = @Content(schema = @Schema(implementation = ApiError.class)))
        })
        @PreAuthorize("hasRole('ADMIN') or #userId == principal.id()")
        @GetMapping("/users/{userId}")
        public WalletResponse getByUserId(@PathVariable Long userId) {
                return walletService.getByUserId(userId);
        }

        /** Returns the current balance of a wallet. */
        @Operation(summary = "Retrieve a wallet's balance")
        @ApiResponses({
                @ApiResponse(responseCode = "200", description = "Current balance", content = @Content(schema = @Schema(implementation = WalletBalanceResponse.class))),
                @ApiResponse(responseCode = "404", description = "Wallet not found", content = @Content(schema = @Schema(implementation = ApiError.class)))
        })
        @PreAuthorize("hasRole('ADMIN') or @walletSecurity.isOwner(#id, authentication)")
        @GetMapping("/{id}/balance")
        public WalletBalanceResponse getBalance(@PathVariable Long id) {
                return walletService.getBalance(id);
        }

        /** Returns the wallet associated with a phone number (the "+" is preserved by the query parameter). */
        @Operation(summary = "Retrieve a wallet by phone number", description = "Any authenticated user (needed to find a transfer recipient).")
        @ApiResponses({
                @ApiResponse(responseCode = "200", description = "Wallet found", content = @Content(schema = @Schema(implementation = WalletResponse.class))),
                @ApiResponse(responseCode = "404", description = "No wallet found for this number", content = @Content(schema = @Schema(implementation = ApiError.class)))
        })
        @PreAuthorize("isAuthenticated()")
        @GetMapping("/phone")
        public WalletResponse getByPhoneNumber(@RequestParam String phoneNumber) {
                return walletService.getByPhoneNumber(phoneNumber);
        }
}
