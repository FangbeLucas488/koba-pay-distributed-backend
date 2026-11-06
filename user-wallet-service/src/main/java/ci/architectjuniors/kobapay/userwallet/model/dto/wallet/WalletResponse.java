package ci.architectjuniors.kobapay.userwallet.model.dto.wallet;

import java.math.BigDecimal;
import java.time.Instant;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Portefeuille numérique")
public record WalletResponse(
        @Schema(example = "1") Long id,
        @Schema(description = "Propriétaire du portefeuille", example = "1") Long userId,
        @Schema(description = "Solde en XOF", example = "15000") BigDecimal balance,
        @Schema(example = "XOF") String currency,
        Instant createdAt,
        @Schema(description = "Prénom du propriétaire", example = "Awa") String ownerFirstName,
        @Schema(description = "Nom du propriétaire", example = "Kouassi") String ownerLastName,
        @Schema(description = "Téléphone du propriétaire", example = "+2250701020304") String ownerPhoneNumber) {
}
