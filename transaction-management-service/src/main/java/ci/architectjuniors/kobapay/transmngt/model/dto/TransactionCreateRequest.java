
package ci.architectjuniors.kobapay.transmngt.model.dto;

import java.math.BigDecimal;

import ci.architectjuniors.kobapay.transmngt.model.entity.TransactionType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Create a transaction (deposit or withdrawal) on a wallet")
public record TransactionCreateRequest(
        @Schema(description = "Wallet ID", example = "1")
        @NotNull(message = "Wallet is required") Long walletId,

        @Schema(description = "Operation type", example = "DEPOSIT")
        @NotNull(message = "Transaction type is required") TransactionType type,

        @Schema(description = "Amount in XOF (integer, minimum 1)", example = "5000")
        @NotNull(message = "Amount is required")
        @DecimalMin(value = "1", message = "The minimum amount is 1 XOF")
        @Digits(integer = 19, fraction = 0, message = "The amount must be an integer (XOF has no cents)") BigDecimal amount,

        @Schema(description = "Optional description", example = "Orange Money deposit")
        @Size(max = 255, message = "The description must not exceed 255 characters") String description) {
}
