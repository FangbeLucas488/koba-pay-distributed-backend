
package ci.architectjuniors.kobapay.userwallet.model.dto.user;


import ci.architectjuniors.kobapay.common.validation.Patterns;
import ci.architectjuniors.kobapay.common.security.Role;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

@Schema(description = "User creation by an administrator")
public record UserRequest(
        @Schema(example = "Kouassi") @NotBlank @Size(max = 100)
        @Pattern(regexp = Patterns.PERSON_NAME, message = "Invalid last name (letters, spaces, hyphens, and apostrophes only)") String lastName,

        @Schema(example = "Yoann") @NotBlank @Size(max = 100)
        @Pattern(regexp = Patterns.PERSON_NAME, message = "Invalid first name (letters, spaces, hyphens, and apostrophes only)") String firstName,

        @Schema(example = "0701020304", description = "Ivorian mobile number (01/05/07), optional +225 or 00225 prefix")
        @NotBlank @Pattern(regexp = Patterns.PHONE_CI, message = "Invalid Ivorian phone number") String phoneNumber,

        @Schema(example = "yoann@kobapay.ci") @NotBlank @Size(max = 150)
        @Email(regexp = "^[^@\\s]+@[^@\\s]+\\.[a-zA-Z]{2,}$", message = "Invalid email address") String email,

        @Schema(description = "8 to 64 characters, with at least one letter and one digit", example = "Secret123",
                accessMode = Schema.AccessMode.WRITE_ONLY)
        @NotBlank @Pattern(regexp = Patterns.PASSWORD, message = "Password: 8 to 64 ASCII characters, with at least one letter and one digit") String password,

        @Schema(description = "Role assigned to the account", example = "USER") @NotNull Role role) {

        @Override
        public String toString() {
                return "UserCreateRequest[email=" + email + ", phoneNumber=" + phoneNumber + ", role=" + role + ", password=***]";
        }
}
