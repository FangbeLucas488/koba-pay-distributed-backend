package ci.architectjuniors.kobapay.common.configuration;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

import ci.architectjuniors.kobapay.common.security.JwtProperties;
import ci.architectjuniors.kobapay.common.security.JwtTokenParser;
import ci.architectjuniors.kobapay.common.security.SecurityErrorHandler;
import ci.architectjuniors.kobapay.common.security.TokenParser;
import tools.jackson.databind.json.JsonMapper;

/**
 * Registers the shared beans in any service that depends on kobapay-common; no component scan of the
 * library package is needed. A service can override a bean by declaring its own.
 */
@AutoConfiguration
@EnableConfigurationProperties(JwtProperties.class)
@Import({ CorsConfig.class, OpenApiConfig.class })
public class KobaPayCommonAutoConfiguration {

    /** Verify-only parser; skipped in the service that issues tokens and provides its own {@link TokenParser}. */
    @Bean
    @ConditionalOnMissingBean(TokenParser.class)
    public JwtTokenParser jwtTokenParser(JwtProperties properties) {
        return new JwtTokenParser(properties);
    }

    @Bean
    @ConditionalOnMissingBean
    public SecurityErrorHandler securityErrorHandler(JsonMapper jsonMapper) {
        return new SecurityErrorHandler(jsonMapper);
    }
}
