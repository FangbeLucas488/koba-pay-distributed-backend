package ci.architectjuniors.kobapay.common.security;

/**
 * Caller rebuilt from the claims of a Keycloak access token, without any database lookup.
 *
 * <p>For a human user, {@code id} is the KobaPay user id (the {@code user_id} claim), {@code subject} is the
 * Keycloak user id and {@code role} is the application role. For a service account (client credentials
 * token, e.g. transaction-management-service) there is no KobaPay user: {@code id} and {@code role} are
 * {@code null}; such a caller is recognised by the scopes of its token, never by an id.
 *
 * @param id      KobaPay user id ({@code user_id} claim), {@code null} for a service account
 * @param subject Keycloak subject ({@code sub} claim)
 * @param role    highest application role found in the token, {@code null} if none
 */
public record AuthUser(Long id, String subject, Role role) {

    /** Convenience constructor for callers that only know the id and the role (mostly tests). */
    public AuthUser(Long id, Role role) {
        this(id, null, role);
    }
}
