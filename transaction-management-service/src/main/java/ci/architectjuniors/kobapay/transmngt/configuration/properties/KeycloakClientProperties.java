package ci.architectjuniors.kobapay.transmngt.configuration.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;

/**
 * How this service authenticates to Keycloak ({@code koba-pay.keycloak.*}) to call user-wallet-service.
 *
 * @param baseUrl      how this service reaches Keycloak, e.g. http://localhost:8180 (inside Docker: http://keycloak:8080)
 * @param realm        name of the realm
 * @param clientId     identity of this service, a confidential client of the realm with a service account
 * @param clientSecret its secret. Keep it in the environment, never in the repository
 */
@Validated
@ConfigurationProperties(prefix = "koba-pay.keycloak")
public record KeycloakClientProperties(
        @NotBlank String baseUrl,
        @NotBlank @DefaultValue("kobapay") String realm,
        @NotBlank @DefaultValue("transaction-management-service") String clientId,
        @NotBlank String clientSecret) {

    public String tokenUri() {
        String base = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        return base + "/realms/" + realm + "/protocol/openid-connect/token";
    }
}
