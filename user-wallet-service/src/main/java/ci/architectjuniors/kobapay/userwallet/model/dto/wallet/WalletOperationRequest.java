package ci.architectjuniors.kobapay.userwallet.model.dto.wallet;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Opération de dépôt ou de retrait")
public record WalletOperationRequest(
        @Schema(description = "Montant en XOF (entier, minimum 1)", example = "5000")
        @NotNull(message = "Le montant est obligatoire")
        @DecimalMin(value = "1", message = "Le montant minimum est de 1 XOF")
        @Digits(integer = 19, fraction = 0, message = "Le montant doit être un entier (XOF n'a pas de centimes)") BigDecimal amount,

        @Schema(description = "Libellé facultatif", example = "Dépôt Orange Money")
        @Size(max = 255, message = "Le libellé ne doit pas dépasser 255 caractères") String description) {
}
