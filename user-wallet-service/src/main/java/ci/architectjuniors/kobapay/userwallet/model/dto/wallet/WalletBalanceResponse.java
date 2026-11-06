package ci.architectjuniors.kobapay.userwallet.model.dto.wallet;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Solde d'un portefeuille")
public record WalletBalanceResponse(
        @Schema(example = "1") Long walletId,
        @Schema(example = "15000") BigDecimal balance,
        @Schema(example = "XOF") String currency) {
}
