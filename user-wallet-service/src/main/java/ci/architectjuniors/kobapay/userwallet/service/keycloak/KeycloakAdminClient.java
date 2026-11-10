package ci.architectjuniors.kobapay.userwallet.service.keycloak;

import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import ci.architectjuniors.kobapay.common.exception.DuplicateResourceException;
import ci.architectjuniors.kobapay.common.security.Role;
import ci.architectjuniors.kobapay.userwallet.configuration.properties.KeycloakProperties;
import ci.architectjuniors.kobapay.userwallet.exception.KeycloakException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientException;
import org.springframework.web.reactive.function.client.WebClientResponseException;

/**
 * User administration in Keycloak (Admin REST API), authenticated as the service account of the admin
 * client. Keycloak is the owner of the credentials: the password is sent once at creation and never stored
 * in KobaPay.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KeycloakAdminClient {

    private static final ParameterizedTypeReference<Map<String, Object>> MAP = new ParameterizedTypeReference<>() {
    };
    private static final ParameterizedTypeReference<List<Map<String, Object>>> LIST_OF_MAPS =
            new ParameterizedTypeReference<>() {
            };
    private static final String DUPLICATE = "Téléphone ou email déjà utilisé";

    private final WebClient webClient;
    private final KeycloakProperties properties;

    private String cachedToken;
    private Instant cachedTokenExpiry = Instant.EPOCH;

    /**
     * Creates the account (enabled, permanent password, role) and returns its Keycloak id. If the role can
     * not be assigned, the half-created account is removed so no orphan stays behind.
     *
     * @throws DuplicateResourceException phone number (username) or email already used in Keycloak
     */
    public String createUser(NewKeycloakUser user) {
        Map<String, Object> body = profileBody(null, user.phoneNumber(), user.email());
        body.put("username", user.phoneNumber());
        body.put("enabled", true);
        body.put("emailVerified", true);
        body.put("credentials", List.of(Map.of("type", "password", "value", user.password(), "temporary", false)));

        String keycloakId;
        try {
            ResponseEntity<Void> response = webClient.post().uri(properties.adminPath() + "/users")
                    .header(HttpHeaders.AUTHORIZATION, bearer())
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(body)
                    .retrieve()
                    .toBodilessEntity()
                    .block();
            keycloakId = idFromLocation(response == null ? null : response.getHeaders().getLocation());
        } catch (WebClientResponseException.Conflict e) {
            throw new DuplicateResourceException(DUPLICATE);
        } catch (WebClientException e) {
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
     * Updates the login data (phone number, email) and the KobaPay id. The password is never changed here.
     * Keycloak replaces ALL the attributes of the user, so {@code userId} must always be sent: leaving it out
     * would erase the {@code user_id} claim from the next tokens.
     */
    public void updateUser(String keycloakId, Long userId, String phoneNumber, String email) {
        Map<String, Object> body = profileBody(userId, phoneNumber, email);
        body.put("username", phoneNumber);
        try {
            webClient.put().uri(properties.adminPath() + "/users/{id}", keycloakId)
                    .header(HttpHeaders.AUTHORIZATION, bearer())
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(body)
                    .retrieve()
                    .toBodilessEntity()
                    .block();
        } catch (WebClientResponseException.Conflict e) {
            throw new DuplicateResourceException(DUPLICATE);
        } catch (WebClientException e) {
            throw new KeycloakException("Could not update the user in Keycloak", e);
        }
    }

    /** Gives the account exactly one application role (USER or ADMIN), replacing the previous one. */
    public void replaceRole(String keycloakId, Role newRole) {
        try {
            List<Map<String, Object>> current = webClient.get()
                    .uri(properties.adminPath() + "/users/{id}/role-mappings/realm", keycloakId)
                    .header(HttpHeaders.AUTHORIZATION, bearer())
                    .retrieve()
                    .bodyToMono(LIST_OF_MAPS)
                    .block();
            List<Map<String, Object>> toRemove = new ArrayList<>();
            if (current != null) {
                for (Map<String, Object> role : current) {
                    if (isApplicationRole(role.get("name")) && !newRole.name().equals(role.get("name"))) {
                        toRemove.add(role);
                    }
                }
            }
            if (!toRemove.isEmpty()) {
                webClient.method(HttpMethod.DELETE)
                        .uri(properties.adminPath() + "/users/{id}/role-mappings/realm", keycloakId)
                        .header(HttpHeaders.AUTHORIZATION, bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue(toRemove)
                        .retrieve()
                        .toBodilessEntity()
                        .block();
            }
            assignRole(keycloakId, newRole);
        } catch (WebClientException e) {
            throw new KeycloakException("Could not change the role in Keycloak", e);
        }
    }

    /** @return nothing: deleting an account that no longer exists is not an error. */
    public void deleteUser(String keycloakId) {
        try {
            webClient.delete().uri(properties.adminPath() + "/users/{id}", keycloakId)
                    .header(HttpHeaders.AUTHORIZATION, bearer())
                    .retrieve()
                    .toBodilessEntity()
                    .block();
        } catch (WebClientResponseException.NotFound e) {
            log.debug("Keycloak user {} was already deleted", keycloakId);
        } catch (WebClientException e) {
            throw new KeycloakException("Could not delete the user in Keycloak", e);
        }
    }

    /** Compensation helper: never throws, the original failure matters more. */
    public void deleteQuietly(String keycloakId) {
        try {
            deleteUser(keycloakId);
        } catch (RuntimeException e) {
            log.warn("Could not clean up Keycloak user {}; remove it manually", keycloakId, e);
        }
    }

    // ------------------------------------------------------------------ internals

    private void assignRole(String keycloakId, Role role) {
        try {
            Map<String, Object> representation = webClient.get()
                    .uri(properties.adminPath() + "/roles/{name}", role.name())
                    .header(HttpHeaders.AUTHORIZATION, bearer())
                    .retrieve()
                    .bodyToMono(MAP)
                    .block();
            webClient.post().uri(properties.adminPath() + "/users/{id}/role-mappings/realm", keycloakId)
                    .header(HttpHeaders.AUTHORIZATION, bearer())
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(List.of(representation))
                    .retrieve()
                    .toBodilessEntity()
                    .block();
        } catch (WebClientException e) {
            throw new KeycloakException("Could not assign the role " + role + " in Keycloak", e);
        }
    }

    /**
     * Only what authentication needs: names and other profile data stay in the KobaPay database.
     * @param userId KobaPay id, {@code null} at creation (it does not exist before the database insert)
     */
    private static Map<String, Object> profileBody(Long userId, String phoneNumber, String email) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("email", email);
        // Declared in the realm user profile; mapped to the "phone_number" and "user_id" claims of the tokens.
        Map<String, List<String>> attributes = new LinkedHashMap<>();
        attributes.put("phone_number", List.of(phoneNumber));
        if (userId != null) {
            attributes.put("user_id", List.of(String.valueOf(userId)));
        }
        body.put("attributes", attributes);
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

    /** Service-account token (client credentials), cached until shortly before it expires. */
    private synchronized String adminToken() {
        if (cachedToken != null && Instant.now().isBefore(cachedTokenExpiry.minusSeconds(30))) {
            return cachedToken;
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", properties.adminClientId());
        form.add("client_secret", properties.adminClientSecret());
        try {
            Map<String, Object> body = webClient.post().uri(properties.openIdPath() + "/token")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(BodyInserters.fromFormData(form))
                    .retrieve()
                    .bodyToMono(MAP)
                    .block();
            if (body == null || !(body.get("access_token") instanceof String token)) {
                throw new KeycloakException("Unexpected admin token response from Keycloak", null);
            }
            long expiresIn = body.get("expires_in") instanceof Number n ? n.longValue() : 60L;
            cachedToken = token;
            cachedTokenExpiry = Instant.now().plusSeconds(expiresIn);
            return token;
        } catch (WebClientException e) {
            throw new KeycloakException("Could not obtain the Keycloak admin token (check the admin client secret)", e);
        }
    }
}
