package ci.architectjuniors.kobapay.transmngt.configuration;

import ci.architectjuniors.kobapay.transmngt.client.UserWalletClientProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Fabrique le {@link WebClient} dédié à user-wallet-service. Il porte une fois pour toutes l'URL
 * de base et la clé inter-services : les appels n'ont plus qu'à donner un chemin.
 * <p>
 * {@link WebClient.Builder} est fourni par Spring Boot (codecs JSON, métriques et traçage déjà
 * branchés) : on part toujours de lui plutôt que de {@code WebClient.create()}.
 */
@Configuration
@EnableConfigurationProperties(UserWalletClientProperties.class)
public class WebClientConfig {

    /** En-tête lu par InternalApiKeyFilter dans user-wallet-service. */
    static final String INTERNAL_API_KEY_HEADER = "X-Internal-Api-Key";

    @Bean
    public WebClient userWalletWebClient(WebClient.Builder builder, UserWalletClientProperties properties) {
        return builder
                .baseUrl(properties.baseUrl())
                .defaultHeader(INTERNAL_API_KEY_HEADER, properties.apiKey())
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }
}
