package ci.architectjuniors.kobapay.userwallet.service.keycloak;

import ci.architectjuniors.kobapay.userwallet.configuration.properties.KeycloakProperties;
import ci.architectjuniors.kobapay.userwallet.exception.InvalidCredentialsException;
import ci.architectjuniors.kobapay.userwallet.exception.InvalidRefreshTokenException;
import ci.architectjuniors.kobapay.userwallet.exception.KeycloakException;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.Map;

/**
 * Login, refresh and logout, delegated to the token endpoint of Keycloak (login client).
 * Keycloak checks the password, applies its brute-force protection, rotates the refresh token and
 * ends the session on logout: nothing of that is re-implemented here.
 */
@Component
public class KeycloakTokenClient {

    private static final ParameterizedTypeReference<Map<String, Object>> MAP = new ParameterizedTypeReference<>() {
    };
    private static final String INVALID_GRANT = "invalid_grant";

    private final RestClient rest;
    private final KeycloakProperties properties;

    public KeycloakTokenClient(RestClient keycloakRestClient, KeycloakProperties properties) {
        this.rest = keycloakRestClient;
        this.properties = properties;
    }

    /**
     * @param username the phone number (normalized) or the email of the account
     * @throws InvalidCredentialsException wrong credentials, disabled or temporarily locked account
     */
    public KeycloakTokens login(String username, String password) {
        MultiValueMap<String, String> form = clientForm();
        form.add("grant_type", "password");
        form.add("username", username);
        form.add("password", password);
        try {
            return toTokens(post("/token", form));
        } catch (RestClientResponseException e) {
            if (isInvalidGrant(e)) {
                throw new InvalidCredentialsException();
            }
            throw new KeycloakException("Keycloak refused the login request: HTTP " + e.getStatusCode().value(), e);
        } catch (RestClientException e) {
            throw new KeycloakException("Keycloak unreachable during login", e);
        }
    }

    /**
     * @throws InvalidRefreshTokenException unknown, expired, revoked or already used refresh token
     */
    public KeycloakTokens refresh(String refreshToken) {
        MultiValueMap<String, String> form = clientForm();
        form.add("grant_type", "refresh_token");
        form.add("refresh_token", refreshToken);
        try {
            return toTokens(post("/token", form));
        } catch (RestClientResponseException e) {
            if (isInvalidGrant(e)) {
                throw new InvalidRefreshTokenException();
            }
            throw new KeycloakException("Keycloak refused the refresh request: HTTP " + e.getStatusCode().value(), e);
        } catch (RestClientException e) {
            throw new KeycloakException("Keycloak unreachable during refresh", e);
        }
    }

    /**
     * Ends the Keycloak session of this refresh token. Silent if it is already invalid (idempotent).
     */
    public void logout(String refreshToken) {
        MultiValueMap<String, String> form = clientForm();
        form.add("refresh_token", refreshToken);
        try {
            rest.post().uri(properties.openIdPath() + "/logout")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException e) {
            if (!isInvalidGrant(e)) {
                throw new KeycloakException("Keycloak refused the logout request: HTTP " + e.getStatusCode().value(), e);
            }
        } catch (RestClientException e) {
            throw new KeycloakException("Keycloak unreachable during logout", e);
        }
    }

    /**
     * Client credentials go in the body (client_secret_post): no escaping problem with special characters.
     */
    private MultiValueMap<String, String> clientForm() {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", properties.loginClientId());
        form.add("client_secret", properties.loginClientSecret());
        return form;
    }

    private Map<String, Object> post(String endpoint, MultiValueMap<String, String> form) {
        return rest.post().uri(properties.openIdPath() + endpoint)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(MAP);
    }

    private static boolean isInvalidGrant(RestClientResponseException e) {
        return e.getResponseBodyAsString().contains(INVALID_GRANT);
    }

    private static KeycloakTokens toTokens(Map<String, Object> body) {
        if (body == null || !(body.get("access_token") instanceof String access)
                || !(body.get("refresh_token") instanceof String refresh)) {
            throw new KeycloakException("Unexpected token response from Keycloak", null);
        }
        long expiresIn = body.get("expires_in") instanceof Number n ? n.longValue() : 0L;
        return new KeycloakTokens(access, refresh, expiresIn);
    }
}
