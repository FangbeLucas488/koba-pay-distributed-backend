package ci.architectjuniors.kobapay.transmngt.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;

/**
 * Ce service ne fait que VÉRIFIER les jetons : user-wallet-service les signe avec le même
 * {@code JWT_SECRET} et le même issuer.
 */
@Validated
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(@NotBlank String secret, @NotBlank String issuer) {
}
