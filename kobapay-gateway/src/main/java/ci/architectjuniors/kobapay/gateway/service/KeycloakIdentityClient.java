package ci.architectjuniors.kobapay.gateway.service;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;

import ci.architectjuniors.kobapay.gateway.configuration.KeycloakIdentityProperties;
import reactor.core.publisher.Mono;

/** Calls the token endpoint of Keycloak on behalf of the front-end. */
@Component
public class KeycloakIdentityClient {

    private final WebClient webClient;
    private final KeycloakIdentityProperties properties;

    public KeycloakIdentityClient(WebClient.Builder webClientBuilder, KeycloakIdentityProperties properties) {
        this.webClient = webClientBuilder.baseUrl(properties.baseUrl()).build();
        this.properties = properties;
    }

    /**
     * Sends a grant to Keycloak after adding the client credentials, which only the
     * server knows.
     * The answer of Keycloak (tokens, or an OAuth error such as
     * {@code invalid_grant}) is returned unchanged,
     * with its HTTP status, so that the front-end can tell a wrong password from an
     * expired refresh token.
     */
    public Mono<ResponseEntity<String>> requestToken(MultiValueMap<String, String> grantForm) {
        MultiValueMap<String, String> keycloakForm = new LinkedMultiValueMap<>(grantForm);
        keycloakForm.add("client_id", properties.clientId());
        keycloakForm.add("client_secret", properties.clientSecret());

        return webClient.post()
                .uri(properties.tokenPath())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(BodyInserters.fromFormData(keycloakForm))
                .exchangeToMono(response -> response.bodyToMono(String.class)
                        .defaultIfEmpty("")
                        .map(body -> {
                            // Only the content type is copied: no cookie or internal header of Keycloak
                            // leaks out
                            HttpHeaders headers = new HttpHeaders();
                            response.headers().contentType().ifPresent(headers::setContentType);
                            return ResponseEntity.status(response.statusCode()).headers(headers).body(body);
                        }));
    }
}
