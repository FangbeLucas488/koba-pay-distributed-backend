package ci.architectjuniors.kobapay.userwallet.model.dto;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Internal wallet view for other services; it is never exposed to end users. Includes the owner's
 * minimal identity so the calling service can persist it without making another request.
 */
@Schema(description = "Portefeuille vu par un autre microservice")
public record InternalWalletResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "1") Long userId,
        @Schema(description = "Solde en XOF", example = "15000") BigDecimal balance,
        @Schema(example = "Awa") String ownerFirstName,
        @Schema(example = "Kouassi") String ownerLastName,
        @Schema(example = "+2250701020304") String ownerPhoneNumber) {
}
