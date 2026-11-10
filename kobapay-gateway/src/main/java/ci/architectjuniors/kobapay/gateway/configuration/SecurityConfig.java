package ci.architectjuniors.kobapay.gateway.configuration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatchers;
import org.springframework.web.cors.reactive.CorsConfigurationSource;

import ci.architectjuniors.kobapay.gateway.security.JsonAccessDeniedHandler;
import ci.architectjuniors.kobapay.gateway.security.JsonAuthenticationEntryPoint;

/**
 * First line of defence: the gateway rejects requests without a valid Keycloak token before routing them.
 *
 * <p>It only checks that the token is genuine (signature, issuer, expiry). Roles, scopes and ownership are NOT
 * checked here: each service enforces its own rules, and also checks that the token is meant for it (audience).
 * The Authorization header is forwarded untouched.
 */
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    /** Routes of the public API that work without a token (credentials are the secret). */
    private static final String[] PUBLIC_AUTH_PATHS = {
            "/api/v1/auth/register", "/api/v1/auth/login", "/api/v1/auth/refresh", "/api/v1/auth/logout" };

    /**
     * Public routes get their own chain with no bearer-token processing at all, so a stale or expired token sent
     * along by a client can never turn login or refresh into a 401.
     */
    @Bean
    @Order(1)
    SecurityWebFilterChain publicAuthFilterChain(ServerHttpSecurity http, CorsConfigurationSource corsSource) {
        return http
                .securityMatcher(ServerWebExchangeMatchers.pathMatchers(HttpMethod.POST, PUBLIC_AUTH_PATHS))
                .csrf(ServerHttpSecurity.CsrfSpec::disable) // Stateless API; no cookie-based authentication.
                .cors(cors -> cors.configurationSource(corsSource))
                .authorizeExchange(exchanges -> exchanges.anyExchange().permitAll())
                .build();
    }

    @Bean
    @Order(2)
    SecurityWebFilterChain apiFilterChain(ServerHttpSecurity http, CorsConfigurationSource corsSource,
            ReactiveJwtDecoder jwtDecoder, JsonAuthenticationEntryPoint entryPoint,
            JsonAccessDeniedHandler accessDeniedHandler) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .cors(cors -> cors.configurationSource(corsSource))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .authorizeExchange(exchanges -> exchanges
                        .pathMatchers(HttpMethod.OPTIONS).permitAll()
                        .pathMatchers("/actuator/health/**").permitAll()
                        // Service-to-service routes: never reachable from outside, whatever the token.
                        .pathMatchers("/api/v1/wallets/*/credit", "/api/v1/wallets/*/debit").denyAll()
                        .pathMatchers("/api/v1/**").authenticated()
                        // Default deny: anything that is not a declared API route is refused.
                        .anyExchange().denyAll())
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtDecoder(jwtDecoder))
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .build();
    }

    /** Downloads the realm public keys lazily (the gateway may start before Keycloak) and caches them. */
    @Bean
    ReactiveJwtDecoder reactiveJwtDecoder(GatewayProperties properties) {
        NimbusReactiveJwtDecoder decoder = NimbusReactiveJwtDecoder.withJwkSetUri(properties.jwkSetUri()).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(properties.issuer()));
        return decoder;
    }
}
