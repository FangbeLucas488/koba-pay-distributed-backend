package ci.architectjuniors.kobapay.userwallet.support;

import ci.architectjuniors.kobapay.common.security.KeycloakJwtAuthenticationConverter;
import ci.architectjuniors.kobapay.common.security.Role;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;
import java.util.Map;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;

/**
 * Builds the authentication Keycloak would produce, so security tests do not need a running Keycloak.
 */
public final class TestTokens {

    private static final KeycloakJwtAuthenticationConverter CONVERTER = new KeycloakJwtAuthenticationConverter();

    private TestTokens() {
    }

    /**
     * A logged-in user with the given role and scopes (what Keycloak puts in the token).
     */
    public static RequestPostProcessor user(Long userId, Role role, String... scopes) {
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "RS256")
                .subject("kc-" + userId)
                .claim("user_id", userId)
                .claim("realm_access", Map.of("roles", List.of(role.name())))
                .claim("scope", String.join(" ", scopes))
                .build();
        return authentication(CONVERTER.convert(jwt));
    }

    /**
     * A service account (client credentials token): no user id, no role, only scopes.
     */
    public static RequestPostProcessor service(String... scopes) {
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "RS256")
                .subject("service-account")
                .claim("scope", String.join(" ", scopes))
                .build();
        return authentication(CONVERTER.convert(jwt));
    }
}
