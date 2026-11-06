package ci.architectjuniors.kobapay.userwallet.model.dto.auth;

import ci.architectjuniors.kobapay.common.validation.Patterns;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "Registration data")
public record RegisterRequest(
        @Schema(example = "Emmanuel") @NotBlank @Size(max = 100) @Pattern(regexp = Patterns.PERSON_NAME, message = "Nom invalide (lettres, espaces, - et ' uniquement)") String lastName,

        @Schema(example = "Yoann") @NotBlank @Size(max = 100) @Pattern(regexp = Patterns.PERSON_NAME, message = "Prénom invalide (lettres, espaces, - et ' uniquement)") String firstName,

        @Schema(example = "0701020304", description = "Ivorian mobile number (01/05/07), optional +225 or 00225 prefix") @NotBlank @Pattern(regexp = Patterns.PHONE_CI, message = "Numéro ivoirien invalide") String phoneNumber,

        @Schema(example = "yoann@kobapay.ci") @NotBlank @Size(max = 150) @Email(regexp = "^[^@\\s]+@[^@\\s]+\\.[a-zA-Z]{2,}$", message = "Email invalide") String email,

        @Schema(description = "8 to 64 characters, at least one letter and one digit", example = "Secret123") @NotBlank @Pattern(regexp = Patterns.PASSWORD, message = "Mot de passe : 8 à 64 caractères ASCII, avec au moins une lettre et un chiffre") String password) {

    @Override
    public String toString() { // never expose the password in logs
        return "RegisterRequest[email=" + email + ", phoneNumber=" + phoneNumber + ", password=***]";
    }
}