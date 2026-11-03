package ci.architectjuniors.kobapay.userwallet.configuration;

import ci.architectjuniors.kobapay.userwallet.configuration.properties.RefreshTokenProperties;
import ci.architectjuniors.kobapay.userwallet.service.auth.JwtService;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

import ci.architectjuniors.kobapay.common.security.JwtProperties;
import ci.architectjuniors.kobapay.common.security.SecurityDefaults;
import ci.architectjuniors.kobapay.common.security.SecurityErrorHandler;

/**
 * user-wallet-service is an independent service: it issues the JWTs and protects its own routes.
 * Only registration and login are public; every other route needs a valid bearer token and is
 * further restricted with {@code @PreAuthorize} on the controllers.
 *
 * <p>The {@code /internal/**} routes belong to {@link InternalSecurityConfig} (service tokens only); this
 * user chain runs after it and refuses them outright.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@EnableConfigurationProperties({ JwtProperties.class, RefreshTokenProperties.class })
public class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    @Order(2)
    SecurityFilterChain filterChain(HttpSecurity http, JwtService jwtService, SecurityErrorHandler errors)
            throws Exception {
        SecurityDefaults.baseline(http, jwtService, errors)
                .authorizeHttpRequests(a -> a
                        .requestMatchers(SecurityDefaults.TECHNICAL_PATHS).permitAll()
                        .requestMatchers("/internal/**").denyAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/register", "/api/v1/auth/login").permitAll()
                        .anyRequest().authenticated());
        return http.build();
    }
}
