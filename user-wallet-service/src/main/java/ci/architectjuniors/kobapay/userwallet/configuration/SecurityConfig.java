package ci.architectjuniors.kobapay.userwallet.configuration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;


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
        SecurityFilterChain filterChain(HttpSecurity http, JwtService jwtService, SecurityErrorHandler errors,
                        // Vide = aucun appel interne accepté (échec "fermé"), ce qui garde les tests existants intacts
                        @Value("${app.internal.api-key:}") String internalApiKey)
                        throws Exception {
                http
                                .csrf(AbstractHttpConfigurer::disable) // API stateless, jeton Bearer (pas de cookie)
                                .cors(Customizer.withDefaults()) // réutilise le CorsConfig MVC
                                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                                .authorizeHttpRequests(a -> a
                                                .requestMatchers(HttpMethod.POST, "/api/v1/auth/register",
                                                                "/api/v1/auth/login",
                                                                "/api/v1/auth/refresh", "/api/v1/auth/logout")
                                                .permitAll()
                                                .requestMatchers("/error").permitAll()
                                                .requestMatchers("/actuator/health/**", "/actuator/info").permitAll()
                                                .requestMatchers("/v3/api-docs/**", "/swagger-ui/**",
                                                                "/swagger-ui.html")
                                                .permitAll()
                                                // Appels de microservice à microservice : clé inter-services uniquement
                                                .requestMatchers("/internal/**").hasRole("INTERNAL")
                                                .anyRequest().authenticated())
                                .exceptionHandling(e -> e.authenticationEntryPoint(errors).accessDeniedHandler(errors))
                                .addFilterBefore(new JwtAuthenticationFilter(jwtService),
                                                UsernamePasswordAuthenticationFilter.class)
                                .addFilterBefore(new InternalApiKeyFilter(internalApiKey),
                                                UsernamePasswordAuthenticationFilter.class);
                return http.build();
        }
}