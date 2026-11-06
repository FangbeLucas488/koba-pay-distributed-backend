package ci.architectjuniors.kobapay.userwallet.model.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @Schema(description = "Phone number or email", example = "0701020304") @NotBlank @Size(max = 150) String identifier,
        @NotBlank @Size(max = 64) String password) {

    @Override
    public String toString() {
        return "LoginRequest[identifier=" + identifier + ", password=***]";
    }
}