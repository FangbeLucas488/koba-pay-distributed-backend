package ci.architectjuniors.kobapay.common.configuration;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import ci.architectjuniors.kobapay.common.security.KeycloakJwtAuthenticationConverter;
import ci.architectjuniors.kobapay.common.security.KeycloakSecurityProperties;
import ci.architectjuniors.kobapay.common.security.SecurityErrorHandler;
import java.util.List;
import tools.jackson.databind.json.JsonMapper;

/**
 * Registers the shared beans in any service that depends on kobapay-common; no component scan of the
 * library package is needed. A service can override a bean by declaring its own.
 */
@AutoConfiguration
@EnableConfigurationProperties(KeycloakSecurityProperties.class)
@Import({ CorsConfig.class, OpenApiConfig.class })
public class KobaPayCommonAutoConfiguration {

    /**
     * Decoder for the Keycloak access tokens. A token is accepted only if all of this holds: RS256 signature
     * checked against the realm public keys (downloaded lazily from the JWKS endpoint and cached, so Keycloak
     * may start after the service), not expired, {@code iss} equal to the configured issuer, and {@code aud}
     * containing the name of this service.
     */
    @Bean
    @ConditionalOnMissingBean(JwtDecoder.class)
    public JwtDecoder keycloakJwtDecoder(KeycloakSecurityProperties properties) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(properties.resolvedJwkSetUri()).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<Jwt>(
                JwtValidators.createDefaultWithIssuer(properties.issuer()),
                new JwtClaimValidator<List<String>>(JwtClaimNames.AUD,
                        audience -> audience != null && audience.contains(properties.audience()))));
        return decoder;
    }

    @Bean
    @ConditionalOnMissingBean
    public KeycloakJwtAuthenticationConverter keycloakJwtAuthenticationConverter() {
        return new KeycloakJwtAuthenticationConverter();
    }

    @Bean
    @ConditionalOnMissingBean
    public SecurityErrorHandler securityErrorHandler(JsonMapper jsonMapper) {
        return new SecurityErrorHandler(jsonMapper);
    }
}
