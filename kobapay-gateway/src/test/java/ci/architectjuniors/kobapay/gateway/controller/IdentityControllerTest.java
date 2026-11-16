package ci.architectjuniors.kobapay.gateway.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.BodyInserters;

import ci.architectjuniors.kobapay.gateway.service.KeycloakIdentityClient;
import reactor.core.publisher.Mono;

class IdentityControllerTest {

    private final KeycloakIdentityClient client = mock(KeycloakIdentityClient.class);
    private final WebTestClient http = WebTestClient.bindToController(new IdentityController(client)).build();

    @Test
    void passwordGrantIsForwardedAndKeycloakAnswerIsReturned() {
        when(client.requestToken(any())).thenReturn(Mono.just(ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"access_token\":\"access\"}")));

        http.post().uri("/identity-service/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(BodyInserters.fromFormData("grant_type", "password")
                        .with("username", "+2250701020304")
                        .with("password", "Secret123"))
                .exchange()
                .expectStatus().isOk()
                .expectBody().json("{\"access_token\":\"access\"}");

        verify(client).requestToken(argThat(form -> "password".equals(form.getFirst("grant_type"))
                && "+2250701020304".equals(form.getFirst("username"))
                && "Secret123".equals(form.getFirst("password"))));
    }

    @Test
    void refreshGrantNeedsOnlyTheRefreshToken() {
        when(client.requestToken(any())).thenReturn(Mono.just(ResponseEntity.<String>ok().build()));

        http.post().uri("/identity-service/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(BodyInserters.fromFormData("grant_type", "refresh_token")
                        .with("refresh_token", "rotated-token"))
                .exchange()
                .expectStatus().isOk();

        verify(client).requestToken(argThat(form -> form.size() == 2
                && "rotated-token".equals(form.getFirst("refresh_token"))));
    }

    @Test
    void unsupportedGrantIsRejectedWithoutCallingKeycloak() {
        http.post().uri("/identity-service/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(BodyInserters.fromFormData("grant_type", "client_credentials"))
                .exchange()
                .expectStatus().isBadRequest();

        verifyNoInteractions(client);
    }
}
