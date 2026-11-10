package ci.architectjuniors.kobapay.transmngt.configuration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;

import ci.architectjuniors.kobapay.common.security.SecurityDefaults;
import ci.architectjuniors.kobapay.common.security.SecurityErrorHandler;
import ci.architectjuniors.kobapay.common.security.KeycloakJwtAuthenticationConverter;

/**
 * transaction-management-service is an independent service with its own protection: it manages no
 * accounts (no login or refresh here), validates the bearer JWT signed by Keycloak, and
 * every business route requires authentication plus a role, scope or ownership check ({@code @PreAuthorize}).
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, KeycloakJwtAuthenticationConverter converter, SecurityErrorHandler errors)
            throws Exception {
        SecurityDefaults.baseline(http, converter, errors)
                .authorizeHttpRequests(a -> a
                        .requestMatchers(SecurityDefaults.TECHNICAL_PATHS).permitAll()
                        .anyRequest().authenticated());
        return http.build();
    }
}
