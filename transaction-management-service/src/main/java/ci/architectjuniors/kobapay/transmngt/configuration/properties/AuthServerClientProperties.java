package ci.architectjuniors.kobapay.transmngt.configuration.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;

/**
 * How this service authenticates to auth-server ({@code koba-pay.auth-server.*}).
 *
 * @param issuer       base URL of auth-server, for example http://localhost:9000 (token endpoint: /oauth2/token)
 * @param clientId     identity of this service, registered in auth-server
 * @param clientSecret its secret. Keep it in the environment, never in the repository
 */
@Validated
@ConfigurationProperties(prefix = "koba-pay.auth-server")
public record AuthServerClientProperties(
        @NotBlank String issuer,
        @NotBlank @DefaultValue("transaction-management-service") String clientId,
        @NotBlank String clientSecret) {

    public String tokenUri() {
        return issuer.endsWith("/") ? issuer + "oauth2/token" : issuer + "/oauth2/token";
    }
}
