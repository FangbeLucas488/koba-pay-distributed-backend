package ci.architectjuniors.kobapay.transmngt.configuration.properties;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Settings used to sign the per-operation JWTs sent to user-wallet-service ({@code koba-pay.service-jwt.*}).
 *
 * @param privateKey RSA private key, PKCS#8 (Base64 DER, or PEM). Only this service holds it: user-wallet-service
 *                   gets the matching public key, which can verify tokens but never create them
 * @param issuer     {@code iss} claim: the identity of this service
 * @param audience   {@code aud} claim: the service the token is meant for
 * @param ttl        token lifetime; a token is signed again for every call, so keep it short
 */
@Validated
@ConfigurationProperties(prefix = "koba-pay.service-jwt")
public record ServiceJwtProperties(
        @NotBlank String privateKey,
        @NotBlank @DefaultValue("transaction-management-service") String issuer,
        @NotBlank @DefaultValue("user-wallet-service") String audience,
        @NotNull @DefaultValue("30s") Duration ttl) {
}
