package ci.architectjuniors.kobapay.transmngt.configuration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;

import ci.architectjuniors.kobapay.common.security.SecurityDefaults;
import ci.architectjuniors.kobapay.common.security.SecurityErrorHandler;
import ci.architectjuniors.kobapay.common.security.TokenParser;

/**
 * transaction-management-service is an independent service with its own protection: it manages no
 * accounts (no login or refresh here), verifies the bearer JWT signed by user-wallet-service, and
 * every business route requires authentication plus a role/ownership check ({@code @PreAuthorize}).
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, TokenParser tokenParser, SecurityErrorHandler errors)
            throws Exception {
        SecurityDefaults.baseline(http, tokenParser, errors)
                .authorizeHttpRequests(a -> a
                        .requestMatchers(SecurityDefaults.TECHNICAL_PATHS).permitAll()
                        .anyRequest().authenticated());
        return http.build();
    }
}
