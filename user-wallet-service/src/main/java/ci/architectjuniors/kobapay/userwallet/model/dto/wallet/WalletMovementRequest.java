package ci.architectjuniors.kobapay.userwallet.model.dto.wallet;

import java.math.BigDecimal;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Credit or debit of a wallet, requested by transaction-management-service")
public record WalletMovementRequest(
        @Schema(description = "Amount in XOF (integer, minimum 1)", example = "5000")
        @NotNull(message = "Le montant est obligatoire")
        @DecimalMin(value = "1", message = "Le montant minimum est de 1 XOF")
        @Digits(integer = 19, fraction = 0, message = "Le montant doit être un entier (XOF n'a pas de centimes)") BigDecimal amount,

        @Schema(description = "Idempotency key: replaying the same reference does not change the balance a second time")
        @NotNull(message = "La référence est obligatoire") UUID reference) {
}
