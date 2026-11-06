package ci.architectjuniors.kobapay.transmngt.configuration;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * WebClient for user-wallet-service. Authentication is added per request by {@code UserWalletClientImpl}
 * (the caller's JWT for reads, the OAuth2 access token of this service for balance changes), so this
 * client only carries the base URL and default headers.
 */
@Configuration
@EnableConfigurationProperties(UserWalletClientProperties.class)
public class WebClientConfig {

    @Bean
    public WebClient userWalletWebClient(WebClient.Builder builder, UserWalletClientProperties properties) {
        return builder
                .baseUrl(properties.baseUrl())
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }
}
