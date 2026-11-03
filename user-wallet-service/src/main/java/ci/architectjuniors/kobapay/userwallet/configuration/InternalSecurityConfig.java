package ci.architectjuniors.kobapay.userwallet.configuration;

import ci.architectjuniors.kobapay.userwallet.configuration.properties.ServiceJwtProperties;
import ci.architectjuniors.kobapay.userwallet.service.auth.ServiceTokenFilter;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import ci.architectjuniors.kobapay.common.security.SecurityErrorHandler;

/**
 * Security of the {@code /internal/**} routes, reserved for other KobaPay services.
 *
 * <p>This chain is evaluated before the user chain of {@link SecurityConfig} and only accepts the
 * per-operation service JWT: a user token, even an administrator's, never opens these routes.
 */
@Configuration
@EnableConfigurationProperties(ServiceJwtProperties.class)
public class InternalSecurityConfig {

    @Bean
    @Order(1)
    SecurityFilterChain internalFilterChain(HttpSecurity http, ServiceTokenGuard guard, SecurityErrorHandler errors)
            throws Exception {
        return http
                .securityMatcher("/internal/**")
                .csrf(AbstractHttpConfigurer::disable) // Stateless, server-to-server; no cookies.
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(e -> e.authenticationEntryPoint(errors).accessDeniedHandler(errors))
                .addFilterBefore(new ServiceTokenFilter(guard), UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(a -> a.anyRequest().hasRole("SERVICE"))
                .build();
    }
}
