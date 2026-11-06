package ci.architectjuniors.kobapay.common.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;

/**
 * How a service validates the access tokens issued by Keycloak ({@code koba-pay.security.*}).
 *
 * <p>The two URLs are deliberately separate: the {@code issuer} is the public address of the realm (it is
 * the {@code iss} claim of every token and never changes), while the {@code jwkSetUri} is the address the
 * service really uses to download the public keys (inside Docker it is {@code http://keycloak:8080/...},
 * which is not the public address).
 *
 * @param issuer    expected {@code iss} claim, e.g. {@code http://localhost:8180/realms/kobapay}
 * @param jwkSetUri where the realm public keys are downloaded; defaults to {@code <issuer>/protocol/openid-connect/certs}
 * @param audience  expected {@code aud} claim: the name of this service (e.g. {@code user-wallet-service})
 */
@Validated
@ConfigurationProperties(prefix = "koba-pay.security")
public record KeycloakSecurityProperties(
        @NotBlank String issuer,
        String jwkSetUri,
        @NotBlank String audience) {

    /** The configured key URL, or the standard Keycloak one derived from the issuer. */
    public String resolvedJwkSetUri() {
        if (jwkSetUri != null && !jwkSetUri.isBlank()) {
            return jwkSetUri;
        }
        return (issuer.endsWith("/") ? issuer.substring(0, issuer.length() - 1) : issuer)
                + "/protocol/openid-connect/certs";
    }
}
