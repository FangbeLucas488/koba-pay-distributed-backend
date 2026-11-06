package ci.architectjuniors.kobapay.common.configuration;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;

/**
 * OpenAPI definition shared by all services, with the bearer-JWT scheme applied to every route.
 * Public routes opt out with {@code @SecurityRequirements}. Each service customises the text through
 * {@code koba-pay.api.*} properties.
 */
@Configuration
@ConditionalOnClass(name = "io.swagger.v3.oas.models.OpenAPI")
public class OpenApiConfig {

    private static final String BEARER_SCHEME = "bearerAuth";

    @Bean
    @ConditionalOnMissingBean(OpenAPI.class)
    public OpenAPI kobaPayOpenApi(
            @Value("${koba-pay.api.title:Koba-Pay API}") String title,
            @Value("${koba-pay.api.description:REST API of the Koba-Pay Mobile Money Super App. "
                    + "Amounts are expressed in XOF (no decimals).}") String description,
            @Value("${koba-pay.api.version:1.0.0}") String version,
            @Value("${koba-pay.api.server-url:http://localhost:8080}") String serverUrl) {
        return new OpenAPI()
                .info(new Info().title(title).version(version).description(description)
                        .contact(new Contact().name("Koba-Pay Team")))
                .servers(List.of(new Server().url(serverUrl).description("Server for the current environment")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME))
                .components(new Components().addSecuritySchemes(BEARER_SCHEME,
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")));
    }
}
