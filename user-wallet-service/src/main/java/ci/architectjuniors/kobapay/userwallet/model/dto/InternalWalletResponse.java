package ci.architectjuniors.kobapay.userwallet.model.dto;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Vue d'un portefeuille destinée aux autres microservices (jamais exposée aux
 * utilisateurs). Contient l'identité minimale du propriétaire pour que le
 * service appelant puisse l'enregistrer sans refaire d'appel.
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
