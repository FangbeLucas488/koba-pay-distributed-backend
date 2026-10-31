
package ci.architectjuniors.kobapay.userwallet.configuration;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import io.swagger.v3.oas.models.tags.Tag;
import org.springframework.context.annotation.Profile;

@Configuration
public class OpenApiConfig {

        @Bean
        public OpenAPI kobaPayOpenApi(@Value("${koba-pay.api.version}") String version,
                                      @Value("${koba-pay.api.server-url}") String serverUrl) {
                return new OpenAPI()
                        .info(new Info()
                                .title("Koba-Pay User Wallet Service API")
                                .version(version)
                                .description("""
                                                Microservice of the Koba-Pay Mobile Money Super App, responsible for \
                                                user management (accounts, authentication, roles) and wallets (balances).
                                                Transactions and transfers are handled by the Transaction Management service.
                                                Amounts are expressed in XOF (CFA francs, no decimal places).
                                                Phone numbers must follow the Ivory Coast format: +225 followed by 10 digits.""")
                                .contact(new Contact().name("Koba-Pay Team")))
                        .servers(List.of(new Server().url(serverUrl)
                                .description("Server for the current environment")))
                        .addSecurityItem(new io.swagger.v3.oas.models.security.SecurityRequirement()
                                .addList("bearerAuth"))
                        .components(new io.swagger.v3.oas.models.Components().addSecuritySchemes("bearerAuth",
                                new io.swagger.v3.oas.models.security.SecurityScheme()
                                        .type(io.swagger.v3.oas.models.security.SecurityScheme.Type.HTTP)
                                        .scheme("bearer").bearerFormat("JWT")))
                        .tags(List.of(
                                new Tag().name("Users").description("User management"),
                                new Tag().name("Wallets").description(
                                        "Wallets, balances, deposits, and withdrawals"),
                                new Tag().name("Transactions").description(
                                        "Transaction history and management")));
        }
}
