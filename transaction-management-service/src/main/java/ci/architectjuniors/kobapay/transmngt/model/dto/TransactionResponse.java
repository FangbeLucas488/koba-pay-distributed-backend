package ci.architectjuniors.kobapay.transmngt.model.dto;

import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionStatus;
import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Schema(description = "Transaction on a wallet")
public record TransactionResponse(
        @Schema(example = "100") Long id,
        @Schema(description = "Unique public reference", example = "3f2b8c1e-5d4a-4e9b-8a7c-1d2e3f4a5b6c") UUID reference,
        @Schema(example = "1") Long walletId,
        TransactionType type,
        TransactionStatus status,
        @Schema(description = "Amount in XOF", example = "5000") BigDecimal amount,
        @Schema(description = "Wallet balance after the operation", example = "15000") BigDecimal balanceAfter,
        @Schema(example = "Orange Money deposit") String description,
        Instant createdAt,
        @Schema(description = "Reference shared by the two legs of a transfer; null for a regular deposit or withdrawal", nullable = true) UUID transferReference,
        @Schema(description = "Other party of a transfer: the recipient on a WITHDRAWAL, the sender on a DEPOSIT; "
                + "null for a regular deposit or withdrawal", nullable = true) TransactionCounterparty counterparty,
        Instant reversedAt,
        UUID reversalOfTransferReference,
        @Schema(description = "Full name of the wallet owner", example = "Kouassi Awa") String ownerName) {

    /**
     * Compatibility constructor (13 arguments): keeps existing callers and tests compiling.
     */
    public TransactionResponse(Long id, UUID reference, Long walletId, TransactionType type,
                               TransactionStatus status, BigDecimal amount, BigDecimal balanceAfter,
                               String description, Instant createdAt, UUID transferReference,
                               TransactionCounterparty counterparty, Instant reversedAt,
                               UUID reversalOfTransferReference) {
        this(id, reference, walletId, type, status, amount, balanceAfter, description, createdAt,
                transferReference, counterparty, reversedAt, reversalOfTransferReference, null);
    }
}
