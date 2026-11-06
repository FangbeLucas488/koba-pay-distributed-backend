package ci.architectjuniors.kobapay.userwallet.service.keycloak;

/**
 * Tokens returned by Keycloak after a login or a refresh.
 *
 * @param accessToken  short-lived JWT sent to the APIs
 * @param refreshToken long-lived token used only to get a new access token (rotated by Keycloak at each use)
 * @param expiresIn    lifetime of the access token, in seconds
 */
public record KeycloakTokens(String accessToken, String refreshToken, long expiresIn) {
}
