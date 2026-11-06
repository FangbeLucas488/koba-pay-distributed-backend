package ci.architectjuniors.kobapay.common.security;

import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;

/**
 * Security baseline shared by every KobaPay service: stateless, OAuth2 resource server validating the
 * Keycloak access tokens, JSON 401/403. Each service still declares its own route rules after calling
 * {@link #baseline}.
 */
public final class SecurityDefaults {

    /** Technical endpoints that stay reachable without a token (probes and API docs). */
    public static final String[] TECHNICAL_PATHS = {
            "/error", "/actuator/health/**", "/actuator/info",
            "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html" };

    private SecurityDefaults() {
    }

    public static HttpSecurity baseline(HttpSecurity http, KeycloakJwtAuthenticationConverter converter,
            SecurityErrorHandler errors) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable) // Stateless API; no cookie-based authentication.
                .cors(Customizer.withDefaults()) // Reuse the MVC CORS configuration.
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(e -> e.authenticationEntryPoint(errors).accessDeniedHandler(errors))
                // The JwtDecoder bean (signature, issuer, expiry, audience) is picked up automatically.
                .oauth2ResourceServer(o -> o
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(converter))
                        .authenticationEntryPoint(errors)
                        .accessDeniedHandler(errors));
    }
}
