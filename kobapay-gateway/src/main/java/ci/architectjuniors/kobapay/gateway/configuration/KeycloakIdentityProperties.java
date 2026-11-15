package ci.architectjuniors.kobapay.gateway.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;

/**
 * How the gateway reaches Keycloak to issue tokens
 * ({@code koba-pay.keycloak.*}).
 *
 * @param baseUrl      how the gateway reaches Keycloak (inside Docker:
 *                     {@code http://keycloak:8080})
 * @param realm        name of the realm
 * @param clientId     confidential client used for the login and refresh grants
 * @param clientSecret secret of that client; it stays on the server and is
 *                     never sent to the browser
 */
@Validated
@ConfigurationProperties(prefix = "koba-pay.keycloak")
public record KeycloakIdentityProperties(
        @NotBlank @DefaultValue("http://localhost:8180") String baseUrl,
        @NotBlank @DefaultValue("kobapay") String realm,
        @NotBlank @DefaultValue("kobapay-auth") String clientId,
        @NotBlank String clientSecret) {

    /** Path of the OpenID Connect token endpoint of the realm. */
    public String tokenPath() {
        return "/realms/" + realm + "/protocol/openid-connect/token";
    }
}
