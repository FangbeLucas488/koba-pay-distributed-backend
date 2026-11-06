package ci.architectjuniors.kobapay.common.exception;

import java.time.Instant;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Format standard des erreurs de l'API")
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiError(
        @Schema(example = "2026-10-07T10:15:30Z") Instant timestamp,
        @Schema(example = "404") int status,
        @Schema(example = "Not Found") String error,
        @Schema(example = "Utilisateur introuvable (id=99)") String message,
        @Schema(example = "/api/v1/users/99") String path,
        @Schema(description = "Erreurs de validation par champ (400 uniquement)",
                example = "{\"phoneNumber\": \"Format attendu : +225 suivi de 10 chiffres\"}") Map<String, String> fieldErrors) {
}
