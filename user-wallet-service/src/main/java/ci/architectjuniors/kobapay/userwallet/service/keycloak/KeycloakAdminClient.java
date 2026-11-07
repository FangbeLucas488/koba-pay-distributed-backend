package ci.architectjuniors.kobapay.userwallet.service.keycloak;

import ci.architectjuniors.kobapay.common.exception.DuplicateResourceException;
import ci.architectjuniors.kobapay.common.security.Role;
import ci.architectjuniors.kobapay.userwallet.configuration.properties.KeycloakProperties;
import ci.architectjuniors.kobapay.userwallet.exception.KeycloakException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * User administration in Keycloak (Admin REST API), authenticated as the service account of the admin
 * client. Keycloak is the owner of the credentials: the password is sent once at creation and never stored
 * in KobaPay.
 */
@Component
public class KeycloakAdminClient {

    private static final Logger LOG = LoggerFactory.getLogger(KeycloakAdminClient.class);
    private static final ParameterizedTypeReference<Map<String, Object>> MAP = new ParameterizedTypeReference<>() {
    };
    private static final ParameterizedTypeReference<List<Map<String, Object>>> LIST_OF_MAPS =
            new ParameterizedTypeReference<>() {
            };
    private static final String DUPLICATE = "Téléphone ou email déjà utilisé";

    private final RestClient rest;
    private final KeycloakProperties properties;

    private String cachedToken;
    private Instant cachedTokenExpiry = Instant.EPOCH;

    public KeycloakAdminClient(RestClient keycloakRestClient, KeycloakProperties properties) {
        this.rest = keycloakRestClient;
        this.properties = properties;
    }

    /**
     * Creates the account (enabled, permanent password, role) and returns its Keycloak id. If the role can
     * not be assigned, the half-created account is removed so no orphan stays behind.
     *
     * @throws DuplicateResourceException phone number (username) or email already used in Keycloak
     */
    public String createUser(NewKeycloakUser user) {
        Map<String, Object> body = profileBody(user.userId(), user.phoneNumber(), user.email());
        body.put("username", user.phoneNumber());
        body.put("enabled", true);
        body.put("emailVerified", true);
        body.put("credentials", List.of(Map.of("type", "password", "value", user.password(), "temporary", false)));

        String keycloakId;
        try {
            ResponseEntity<Void> response = rest.post().uri(properties.adminPath() + "/users")
                    .header(HttpHeaders.AUTHORIZATION, bearer())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();
            keycloakId = idFromLocation(response.getHeaders().getLocation());
        } catch (HttpClientErrorException.Conflict e) {
            throw new DuplicateResourceException(DUPLICATE);
        } catch (RestClientException e) {
            throw new KeycloakException("Could not create the user in Keycloak", e);
        }

        try {
            assignRole(keycloakId, user.role());
        } catch (RuntimeException e) {
            deleteQuietly(keycloakId);
            throw e;
        }
        return keycloakId;
    }

    /**
     * Updates the login data (phone number, email). The password is never changed here.
     */
    public void updateUser(String keycloakId, Long userId, String phoneNumber, String email) {
        Map<String, Object> body = profileBody(userId, phoneNumber, email);
        body.put("username", phoneNumber);
        try {
            rest.put().uri(properties.adminPath() + "/users/{id}", keycloakId)
                    .header(HttpHeaders.AUTHORIZATION, bearer())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException.Conflict e) {
            throw new DuplicateResourceException(DUPLICATE);
        } catch (RestClientException e) {
            throw new KeycloakException("Could not update the user in Keycloak", e);
        }
    }

    /**
     * Gives the account exactly one application role (USER or ADMIN), replacing the previous one.
     */
    public void replaceRole(String keycloakId, Role newRole) {
        try {
            List<Map<String, Object>> current = rest.get()
                    .uri(properties.adminPath() + "/users/{id}/role-mappings/realm", keycloakId)
                    .header(HttpHeaders.AUTHORIZATION, bearer())
                    .retrieve()
                    .body(LIST_OF_MAPS);
            List<Map<String, Object>> toRemove = new ArrayList<>();
            if (current != null) {
                for (Map<String, Object> role : current) {
                    if (isApplicationRole(role.get("name")) && !newRole.name().equals(role.get("name"))) {
                        toRemove.add(role);
                    }
                }
            }
            if (!toRemove.isEmpty()) {
                rest.method(HttpMethod.DELETE)
                        .uri(properties.adminPath() + "/users/{id}/role-mappings/realm", keycloakId)
                        .header(HttpHeaders.AUTHORIZATION, bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(toRemove)
                        .retrieve()
                        .toBodilessEntity();
            }
            assignRole(keycloakId, newRole);
        } catch (RestClientException e) {
            throw new KeycloakException("Could not change the role in Keycloak", e);
        }
    }

    /**
     * @return nothing: deleting an account that no longer exists is not an error.
     */
    public void deleteUser(String keycloakId) {
        try {
            rest.delete().uri(properties.adminPath() + "/users/{id}", keycloakId)
                    .header(HttpHeaders.AUTHORIZATION, bearer())
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException.NotFound e) {
            LOG.debug("Keycloak user {} was already deleted", keycloakId);
        } catch (RestClientException e) {
            throw new KeycloakException("Could not delete the user in Keycloak", e);
        }
    }

    /**
     * Compensation helper: never throws, the original failure matters more.
     */
    public void deleteQuietly(String keycloakId) {
        try {
            deleteUser(keycloakId);
        } catch (RuntimeException e) {
            LOG.warn("Could not clean up Keycloak user {}; remove it manually", keycloakId, e);
        }
    }

    // ------------------------------------------------------------------ internals

    private void assignRole(String keycloakId, Role role) {
        try {
            Map<String, Object> representation = rest.get()
                    .uri(properties.adminPath() + "/roles/{name}", role.name())
                    .header(HttpHeaders.AUTHORIZATION, bearer())
                    .retrieve()
                    .body(MAP);
            rest.post().uri(properties.adminPath() + "/users/{id}/role-mappings/realm", keycloakId)
                    .header(HttpHeaders.AUTHORIZATION, bearer())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(List.of(representation))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            throw new KeycloakException("Could not assign the role " + role + " in Keycloak", e);
        }
    }

    /**
     * Only what authentication needs: names and other profile data stay in the KobaPay database.
     */
    private static Map<String, Object> profileBody(Long userId, String phoneNumber, String email) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("email", email);
        // Declared in the realm user profile; mapped to the "user_id" and "phone_number" claims of the tokens.
        body.put("attributes", Map.of(
                "user_id", List.of(String.valueOf(userId)),
                "phone_number", List.of(phoneNumber)));
        return body;
    }

    private static boolean isApplicationRole(Object name) {
        for (Role role : Role.values()) {
            if (role.name().equals(name)) {
                return true;
            }
        }
        return false;
    }

    private static String idFromLocation(URI location) {
        if (location == null) {
            throw new KeycloakException("Keycloak did not return the location of the new user", null);
        }
        String path = location.getPath();
        return path.substring(path.lastIndexOf('/') + 1);
    }

    private String bearer() {
        return "Bearer " + adminToken();
    }

    /**
     * Service-account token (client credentials), cached until shortly before it expires.
     */
    private synchronized String adminToken() {
        if (cachedToken != null && Instant.now().isBefore(cachedTokenExpiry.minusSeconds(30))) {
            return cachedToken;
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", properties.adminClientId());
        form.add("client_secret", properties.adminClientSecret());
        try {
            Map<String, Object> body = rest.post().uri(properties.openIdPath() + "/token")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(MAP);
            if (body == null || !(body.get("access_token") instanceof String token)) {
                throw new KeycloakException("Unexpected admin token response from Keycloak", null);
            }
            long expiresIn = body.get("expires_in") instanceof Number n ? n.longValue() : 60L;
            cachedToken = token;
            cachedTokenExpiry = Instant.now().plusSeconds(expiresIn);
            return token;
        } catch (RestClientException e) {
            throw new KeycloakException("Could not obtain the Keycloak admin token (check the admin client secret)", e);
        }
    }
}
