package ci.architectjuniors.kobapay.transmngt.configuration;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Creates the {@link WebClient} for user-wallet-service with the base URL and service-to-service
 * key configured once, so calls only need to provide a path.
 * <p>
 * Spring Boot provides {@link WebClient.Builder} with JSON codecs, metrics, and tracing already
 * configured, so this client reuses it instead of calling {@code WebClient.create()}.
 */
@Configuration
@EnableConfigurationProperties(UserWalletClientProperties.class)
public class WebClientConfig {

    /** Header read by InternalApiKeyFilter in user-wallet-service. */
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
