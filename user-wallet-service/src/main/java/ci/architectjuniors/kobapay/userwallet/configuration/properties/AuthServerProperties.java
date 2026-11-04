package ci.architectjuniors.kobapay.userwallet.configuration.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;

/**
 * Where the access tokens presented on the internal routes come from ({@code koba-pay.auth-server.*}).
 * This service holds no key and no secret for them: it downloads the public keys of the authorization
 * server and can therefore verify tokens, never create them.
 *
 * @param issuer   expected {@code iss} claim; must equal the issuer configured in auth-server
 * @param audience expected {@code aud} claim: the name of this service
 */
@Validated
@ConfigurationProperties(prefix = "koba-pay.auth-server")
public record AuthServerProperties(
        @NotBlank String issuer,
        @NotBlank @DefaultValue("user-wallet-service") String audience) {

    /** Public keys of the authorization server (JWKS endpoint). */
    public String jwkSetUri() {
        return issuer.endsWith("/") ? issuer + "oauth2/jwks" : issuer + "/oauth2/jwks";
    }
}
