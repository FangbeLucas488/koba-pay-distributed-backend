package ci.architectjuniors.kobapay.userwallet.configuration;

import java.util.List;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import ci.architectjuniors.kobapay.userwallet.configuration.properties.AuthServerProperties;

/**
 * Decoder for the access tokens issued by auth-server. A token is accepted only if all of this holds:
 * RS256 signature checked against the JWKS of auth-server, not expired, {@code iss} equal to the
 * configured issuer, and {@code aud} containing this service.
 *
 * <p>User tokens (HS256, signed by this service) are a different thing, checked by
 * {@code SecurityConfig}; they can never pass here because they do not carry an auth-server signature.
 */
@Configuration
@EnableConfigurationProperties(AuthServerProperties.class)
public class ServiceJwtDecoderConfig {

    @Bean
    JwtDecoder serviceJwtDecoder(AuthServerProperties properties) {
        // The JWKS is downloaded lazily on the first token and cached, so auth-server may start after us.
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(properties.jwkSetUri()).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<Jwt>(
                JwtValidators.createDefaultWithIssuer(properties.issuer()),
                new JwtClaimValidator<List<String>>(JwtClaimNames.AUD,
                        audience -> audience != null && audience.contains(properties.audience()))));
        return decoder;
    }
}
