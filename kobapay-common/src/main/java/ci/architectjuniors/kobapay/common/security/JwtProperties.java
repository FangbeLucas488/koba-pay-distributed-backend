package ci.architectjuniors.kobapay.common.security;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * JWT settings shared by every service ({@code app.jwt.*}).
 *
 * @param secret     Base64 / Base64URL HMAC key, at least 256 bits once decoded; identical in all services
 * @param expiration access-token lifetime; only used by the service that issues tokens
 * @param issuer     expected {@code iss} claim; identical in all services
 */
@Validated
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(
        @NotBlank String secret,
        @NotNull @DefaultValue("1h") Duration expiration,
        @NotBlank String issuer) {
}
