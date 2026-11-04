package ci.architectjuniors.kobapay.userwallet.configuration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.SecurityFilterChain;

import ci.architectjuniors.kobapay.common.security.SecurityErrorHandler;

/**
 * Security of the {@code /internal/**} routes, reserved for other KobaPay services (OAuth2 resource server).
 *
 * <p>Access token from auth-server required, and its scope must match the route: {@code wallet:credit}
 * for a credit, {@code wallet:debit} for a debit. Anything else under {@code /internal/**} is refused.
 * This chain is evaluated before the user chain of {@link SecurityConfig}: a user token, even an
 * administrator's, never opens these routes.
 */
@Configuration
public class InternalSecurityConfig {

    @Bean
    @Order(1)
    SecurityFilterChain internalFilterChain(HttpSecurity http, JwtDecoder serviceJwtDecoder,
            SecurityErrorHandler errors) throws Exception {
        return http
                .securityMatcher("/internal/**")
                .csrf(AbstractHttpConfigurer::disable) // Stateless, server-to-server; no cookies.
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(e -> e.authenticationEntryPoint(errors).accessDeniedHandler(errors))
                .oauth2ResourceServer(o -> o
                        .jwt(jwt -> jwt.decoder(serviceJwtDecoder))
                        .authenticationEntryPoint(errors)
                        .accessDeniedHandler(errors))
                // Spring maps each "scope" claim value to the authority "SCOPE_<value>".
                .authorizeHttpRequests(a -> a
                        .requestMatchers(HttpMethod.POST, "/internal/v1/wallets/*/credit")
                                .hasAuthority("SCOPE_wallet:credit")
                        .requestMatchers(HttpMethod.POST, "/internal/v1/wallets/*/debit")
                                .hasAuthority("SCOPE_wallet:debit")
                        .anyRequest().denyAll())
                .build();
    }
}
