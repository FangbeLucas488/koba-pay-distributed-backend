
package ci.architectjuniors.kobapay.userwallet.model.dto.user;

import java.time.Instant;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "User profile")
public record UserResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "Kouassi") String lastName,
        @Schema(example = "Yoann") String firstName,
        @Schema(example = "+2250712345678") String phoneNumber,
        @Schema(example = "yoann@mail.ci") String email,
        @Schema(example = "USER") String role,
        @Schema(description = "Registration date") Instant createdAt,
        @Schema(description = "Associated wallet ID", example = "1") Long walletId) {
}
