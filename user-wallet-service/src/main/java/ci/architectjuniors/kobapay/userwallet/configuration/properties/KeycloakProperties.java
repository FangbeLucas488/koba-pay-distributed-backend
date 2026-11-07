package ci.architectjuniors.kobapay.userwallet.configuration.properties;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * How user-wallet-service talks to Keycloak ({@code koba-pay.keycloak.*}).
 *
 * <p>Two different Keycloak clients are used, so that each secret only grants what it needs:
 * <ul>
 *   <li>the <b>login client</b> exchanges a user's credentials / refresh token for tokens (login, refresh,
 *       logout); it can not manage users;</li>
 *   <li>the <b>admin client</b> is a service account that creates, updates and deletes users (and their
 *       role); it can not log anybody in.</li>
 * </ul>
 *
 * @param baseUrl           how this service reaches Keycloak (inside Docker: {@code http://keycloak:8080})
 * @param realm             name of the realm
 * @param loginClientId     confidential client used for login / refresh / logout
 * @param loginClientSecret its secret
 * @param adminClientId     service-account client used to manage users
 * @param adminClientSecret its secret
 * @param timeout           connection and read timeout of every call to Keycloak
 */
@Validated
@ConfigurationProperties(prefix = "koba-pay.keycloak")
public record KeycloakProperties(
        @NotBlank String baseUrl,
        @NotBlank @DefaultValue("kobapay") String realm,
        @NotBlank @DefaultValue("kobapay-auth") String loginClientId,
        @NotBlank String loginClientSecret,
        @NotBlank @DefaultValue("user-wallet-service-admin") String adminClientId,
        @NotBlank String adminClientSecret,
        @NotNull @DefaultValue("5s") Duration timeout) {

    /**
     * Path of the OpenID Connect endpoints of the realm.
     */
    public String openIdPath() {
        return "/realms/" + realm + "/protocol/openid-connect";
    }

    /**
     * Path of the Admin REST API of the realm.
     */
    public String adminPath() {
        return "/admin/realms/" + realm;
    }
}
