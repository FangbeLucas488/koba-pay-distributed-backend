package ci.architectjuniors.kobapay.gateway.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;

import ci.architectjuniors.kobapay.gateway.service.KeycloakIdentityClient;
import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Mono;

/** Public entry point of the front-end to get tokens from Keycloak. */
@RestController
@RequestMapping("/identity-service")
@RequiredArgsConstructor
public class IdentityController {

    private static final String GRANT_PASSWORD = "password";
    private static final String GRANT_REFRESH_TOKEN = "refresh_token";

    private final KeycloakIdentityClient keycloakIdentityClient;

    /**
     * Login ({@code grant_type=password} with {@code username} and
     * {@code password}) and
     * refresh ({@code grant_type=refresh_token} with {@code refresh_token}).
     * Only these fields are forwarded to Keycloak: the client credentials are added
     * by the gateway.
     */
    @PostMapping(value = "/token", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public Mono<ResponseEntity<String>> token(ServerWebExchange exchange) {
        return exchange.getFormData()
                .flatMap(form -> keycloakIdentityClient.requestToken(toKeycloakGrant(form)))
                .onErrorResume(WebClientRequestException.class, error -> Mono.error(
                        new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Identity provider unreachable")));
    }

    private static MultiValueMap<String, String> toKeycloakGrant(MultiValueMap<String, String> form) {
        String grantType = requiredValue(form, "grant_type", 32);
        MultiValueMap<String, String> grant = new LinkedMultiValueMap<>();
        grant.add("grant_type", grantType);

        switch (grantType) {
            case GRANT_PASSWORD -> {
                grant.add("username", requiredValue(form, "username", 255));
                grant.add("password", requiredValue(form, "password", 1024));
            }
            case GRANT_REFRESH_TOKEN -> grant.add("refresh_token", requiredValue(form, "refresh_token", 8192));
            default -> throw invalidRequest();
        }
        return grant;
    }

    /**
     * A field must be sent exactly once, not blank and not longer than
     * {@code maxLength}.
     */
    private static String requiredValue(MultiValueMap<String, String> form, String name, int maxLength) {
        List<String> values = form.get(name);
        if (values == null || values.size() != 1)
            throw invalidRequest();

        String value = values.get(0);
        if (value == null || value.isBlank() || value.length() > maxLength)
            throw invalidRequest();
        return value;
    }

    private static ResponseStatusException invalidRequest() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid identity request");
    }
}
