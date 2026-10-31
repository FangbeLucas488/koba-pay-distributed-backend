package ci.architectjuniors.kobapay.transmngt.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "The other party of a transfer")
public record TransactionCounterparty(
        @Schema(example = "2") Long userId,
        @Schema(example = "Traoré") String lastName,
        @Schema(example = "Moussa") String firstName,
        @Schema(example = "+2250712345678") String phoneNumber) {
}
