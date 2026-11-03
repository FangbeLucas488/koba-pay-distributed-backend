package ci.architectjuniors.kobapay.common.security;

import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Security baseline shared by every KobaPay service: stateless, JWT-only, JSON 401/403.
 * Each service still declares its own route rules after calling {@link #baseline}.
 */
public final class SecurityDefaults {

    /** Technical endpoints that stay reachable without a token (probes and API docs). */
    public static final String[] TECHNICAL_PATHS = {
            "/error", "/actuator/health/**", "/actuator/info",
            "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html" };

    private SecurityDefaults() {
    }

    public static HttpSecurity baseline(HttpSecurity http, TokenParser tokenParser, SecurityErrorHandler errors)
            throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable) // Stateless API; no cookie-based authentication.
                .cors(Customizer.withDefaults()) // Reuse the MVC CORS configuration.
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(e -> e.authenticationEntryPoint(errors).accessDeniedHandler(errors))
                .addFilterBefore(new JwtAuthenticationFilter(tokenParser), UsernamePasswordAuthenticationFilter.class);
    }
}
