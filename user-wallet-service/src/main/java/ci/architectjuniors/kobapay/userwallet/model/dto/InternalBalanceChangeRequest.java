package ci.architectjuniors.kobapay.userwallet.model.dto;

import java.math.BigDecimal;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Crédit ou débit d'un portefeuille demandé par un autre microservice")
public record InternalBalanceChangeRequest(
        @Schema(description = "Montant en XOF (entier, minimum 1)", example = "5000")
        @NotNull(message = "Le montant est obligatoire")
        @DecimalMin(value = "1", message = "Le montant minimum est de 1 XOF")
        @Digits(integer = 19, fraction = 0, message = "Le montant doit être un entier (XOF n'a pas de centimes)") BigDecimal amount,

        @Schema(description = "Clé d'idempotence : rejouer la même référence ne modifie pas le solde une seconde fois")
        @NotNull(message = "La référence est obligatoire") UUID reference) {
}
