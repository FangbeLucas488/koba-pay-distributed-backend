package ci.architectjuniors.kobapay.userwallet.configuration.properties;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Settings used to verify the short-lived JWTs that another KobaPay service presents on the internal
 * routes ({@code koba-pay.service-jwt.*}).
 *
 * @param publicKey   RSA public key of the calling service (Base64 X.509 DER, or PEM); it can only
 *                    verify tokens, never sign them
 * @param issuer      expected {@code iss} claim (the calling service)
 * @param audience    expected {@code aud} claim (this service)
 * @param clockSkew   tolerated clock difference between the two services
 * @param maxLifetime longest accepted gap between {@code iat} and {@code exp}: a correctly signed but
 *                    long-lived token is refused
 */
@Validated
@ConfigurationProperties(prefix = "koba-pay.service-jwt")
public record ServiceJwtProperties(
        @NotBlank String publicKey,
        @NotBlank @DefaultValue("transaction-management-service") String issuer,
        @NotBlank @DefaultValue("user-wallet-service") String audience,
        @NotNull @DefaultValue("5s") Duration clockSkew,
        @NotNull @DefaultValue("60s") Duration maxLifetime) {
}
