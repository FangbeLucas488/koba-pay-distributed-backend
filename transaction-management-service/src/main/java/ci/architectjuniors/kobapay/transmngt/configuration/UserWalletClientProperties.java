package ci.architectjuniors.kobapay.transmngt.configuration;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Réglages de l'appel vers user-wallet-service ({@code koba-pay.user-wallet.*}).
 *
 * @param baseUrl         ex. http://localhost:8080
 * @param apiKey          clé inter-services, envoyée dans l'en-tête {@code X-Internal-Api-Key}
 * @param responseTimeout durée maximale d'UNE tentative (connexion + réponse)
 * @param maxRetries      nouvelles tentatives après un échec transitoire (0 = aucune). Sans risque :
 *                        les lectures sont idempotentes et les crédits/débits portent une référence
 *                        d'idempotence.
 */
@Validated
@ConfigurationProperties(prefix = "koba-pay.user-wallet")
public record UserWalletClientProperties(
        @NotBlank String baseUrl,
        @NotBlank String apiKey,
        @NotNull @DefaultValue("5s") Duration responseTimeout,
        @Min(0) @DefaultValue("2") int maxRetries) {
}
