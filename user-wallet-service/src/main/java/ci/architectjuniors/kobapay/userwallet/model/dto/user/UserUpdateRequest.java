
package ci.architectjuniors.kobapay.userwallet.model.dto.user;


import ci.architectjuniors.kobapay.common.validation.Patterns;
import ci.architectjuniors.kobapay.common.security.Role;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "Complete user update data (PUT). The password cannot be changed here.")
public record UserUpdateRequest(
        @Schema(description = "Last name", example = "Kouassi", maxLength = 100)
        @NotBlank(message = "Last name is required")
        @Size(max = 100, message = "Last name must not exceed 100 characters") String lastName,

        @Schema(description = "First name", example = "Yoann", maxLength = 100)
        @NotBlank(message = "First name is required")
        @Size(max = 100, message = "First name must not exceed 100 characters") String firstName,

        @Schema(description = "Phone number in Ivory Coast format: +225 followed by 10 digits (unique)",
                example = "+2250712345678", pattern = "^\\+225\\d{10}$")
        @NotBlank(message = "Phone number is required")
        @Pattern(regexp = Patterns.PHONE_CI, message = "Expected format: +225 followed by 10 digits") String phoneNumber,

        @Schema(description = "Email address (unique, stored in lowercase)",
                example = "yoann@mail.ci", maxLength = 255)
        @NotBlank(message = "Email is required")
        @Email(message = "Invalid email address")
        @Size(max = 255, message = "Email must not exceed 255 characters") String email,

        @Schema(description = "Account role. An administrator cannot remove their own ADMIN role.",
                example = "USER", allowableValues = {"USER", "ADMIN"})
        @NotNull(message = "Role is required") Role role) {
}
