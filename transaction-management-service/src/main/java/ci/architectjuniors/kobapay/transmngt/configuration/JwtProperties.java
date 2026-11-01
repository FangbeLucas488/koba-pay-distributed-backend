package ci.architectjuniors.kobapay.transmngt.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;

/**
 * This service only verifies tokens. user-wallet-service signs them with the same
 * {@code JWT_SECRET} and issuer.
 */
@Validated
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(@NotBlank String secret, @NotBlank String issuer) {
}
