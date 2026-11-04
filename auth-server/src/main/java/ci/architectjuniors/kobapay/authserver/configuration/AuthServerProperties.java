package ci.architectjuniors.kobapay.authserver.configuration;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Settings of the authorization server ({@code koba-pay.auth-server.*}).
 *
 * @param issuer                   the {@code iss} claim of every token; the resource servers must be configured
 *                                 with exactly the same value
 * @param privateKey               RSA private key (PKCS#8, Base64 DER or PEM) that signs the tokens. Only this
 *                                 service holds it; the public key is derived from it and published on /oauth2/jwks
 * @param audience                 the {@code aud} claim: the resource server the tokens are meant for
 * @param accessTokenTtl           lifetime of an access token (the client caches it until it expires)
 * @param transactionClientId      OAuth2 client id of transaction-management-service
 * @param transactionClientSecret  its secret (stored hashed in memory, never logged)
 */
@Validated
@ConfigurationProperties(prefix = "koba-pay.auth-server")
public record AuthServerProperties(
        @NotBlank String issuer,
        @NotBlank String privateKey,
        @NotBlank @DefaultValue("user-wallet-service") String audience,
        @NotNull @DefaultValue("5m") Duration accessTokenTtl,
        @NotBlank @DefaultValue("transaction-management-service") String transactionClientId,
        @NotBlank String transactionClientSecret) {
}
