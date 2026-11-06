package ci.architectjuniors.kobapay.transmngt.controller;

import java.net.URI;
import java.util.UUID;

import ci.architectjuniors.kobapay.common.security.AuthUser;
import ci.architectjuniors.kobapay.common.exception.ApiError;
import ci.architectjuniors.kobapay.transmngt.model.dto.MyTransactionRequest;
import ci.architectjuniors.kobapay.common.dto.PageResponse;
import ci.architectjuniors.kobapay.transmngt.model.dto.TransactionCreateRequest;
import ci.architectjuniors.kobapay.transmngt.model.dto.TransactionResponse;
import ci.architectjuniors.kobapay.transmngt.model.dto.TransactionUpdateRequest;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionType;
import ci.architectjuniors.kobapay.transmngt.service.transaction.TransactionService;
import io.swagger.v3.oas.annotations.Parameter;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/transactions")
@RequiredArgsConstructor
@Tag(name = "Transactions", description = "Transaction history and management")
public class TransactionController {

    private final TransactionService transactionService;

    /** Creates a transaction for the wallet specified in the request. */
    @Operation(summary = "Create a transaction",
            description = "Records a deposit or withdrawal and updates the wallet balance.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Transaction created",
                    content = @Content(schema = @Schema(implementation = TransactionResponse.class))),
            @ApiResponse(responseCode = "400", description = "Invalid data",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "Wallet not found",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "Concurrent balance modification",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "422", description = "Insufficient balance for withdrawal",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    public ResponseEntity<TransactionResponse> create(@Valid @RequestBody TransactionCreateRequest request) {
        TransactionResponse created = transactionService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    /** Creates a transaction for the authenticated user's wallet. */
    @Operation(summary = "Deposit or withdraw on my own wallet",
            description = "Records a deposit or withdrawal on the wallet of the authenticated user.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Transaction created",
                    content = @Content(schema = @Schema(implementation = TransactionResponse.class))),
            @ApiResponse(responseCode = "400", description = "Invalid data",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "403", description = "Missing scope wallet:deposit or wallet:withdraw",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "No wallet for this user",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "422", description = "Insufficient balance for withdrawal",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    // The scope decides: wallet:deposit for a deposit, wallet:withdraw for a withdrawal (granted per user by Keycloak).
    @PreAuthorize("(#request.type().name() == 'DEPOSIT' and hasAuthority('SCOPE_wallet:deposit'))"
            + " or (#request.type().name() == 'WITHDRAWAL' and hasAuthority('SCOPE_wallet:withdraw'))")
    @PostMapping("/me")
    public ResponseEntity<TransactionResponse> createMine(
            @Valid @RequestBody MyTransactionRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal AuthUser currentUser) {
        TransactionResponse created = transactionService.createForUser(currentUser.id(), request);
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/v1/transactions/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    /** Searches all transactions using optional filters and pagination. */
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping
    public PageResponse<TransactionResponse> findAll(
            @Parameter(description = "User reference or name (partial search)")
            @RequestParam(required = false) String search,
            @Parameter(description = "Filter by type: DEPOSIT or WITHDRAWAL")
            @RequestParam(required = false) TransactionType type,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return transactionService.findAll(search, type, pageable);
    }

    /** Returns the authenticated user's transaction history. */
    @Operation(summary = "My transaction history", description = "Transactions of the authenticated user, newest first.")
    @GetMapping("/me")
    public PageResponse<TransactionResponse> findMine(
            @Parameter(hidden = true) @AuthenticationPrincipal AuthUser currentUser,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return transactionService.findByUser(currentUser.id(), pageable);
    }

    /** Returns the transaction history for the specified wallet. */
    @Operation(summary = "Transaction history of a wallet")
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/wallet/{walletId}")
    public PageResponse<TransactionResponse> findByWallet(@PathVariable Long walletId,
                                                          @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return transactionService.findByWallet(walletId, pageable);
    }

    /** Returns a transaction by its database ID. */
    @Operation(summary = "Retrieve a transaction by ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Transaction found",
                    content = @Content(schema = @Schema(implementation = TransactionResponse.class))),
            @ApiResponse(responseCode = "404", description = "Transaction not found",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasRole('ADMIN') or @transactionSecurity.isOwner(#id, authentication)")
    @GetMapping("/{id}")
    public TransactionResponse getById(@PathVariable Long id) {
        return transactionService.getById(id);
    }

    /** Returns a transaction by its public reference. */
    @Operation(summary = "Retrieve a transaction by public reference (UUID)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Transaction found",
                    content = @Content(schema = @Schema(implementation = TransactionResponse.class))),
            @ApiResponse(responseCode = "400", description = "Invalid UUID",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "Reference not found",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasRole('ADMIN') or @transactionSecurity.isOwnerByReference(#reference, authentication)")
    @GetMapping("/reference/{reference}")
    public TransactionResponse getByReference(@PathVariable UUID reference) {
        return transactionService.getByReference(reference);
    }

    /** Updates the description of a transaction. */
    @Operation(summary = "Update a transaction description",
            description = "Only the description can be modified; the amount, type, and balance are immutable.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Description updated",
                    content = @Content(schema = @Schema(implementation = TransactionResponse.class))),
            @ApiResponse(responseCode = "400", description = "Invalid data",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "404", description = "Transaction not found",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasRole('ADMIN') or @transactionSecurity.isOwner(#id, authentication)")
    @PatchMapping("/{id}")
    public TransactionResponse updateDescription(@PathVariable Long id,
                                                 @Valid @RequestBody TransactionUpdateRequest request) {
        return transactionService.updateDescription(id, request);
    }

    /** Deletes a transaction that has not completed successfully. */
    @Operation(summary = "Delete an unsuccessful transaction",
            description = "Allowed only for PENDING and FAILED statuses.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Transaction deleted"),
            @ApiResponse(responseCode = "404", description = "Transaction not found",
                    content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "SUCCESS transaction: deletion not allowed",
                    content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        transactionService.delete(id);
        return ResponseEntity.noContent().build();
    }
}