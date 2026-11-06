package ci.architectjuniors.kobapay.userwallet.service.keycloak;

import ci.architectjuniors.kobapay.common.security.Role;

/**
 * What KobaPay hands over to Keycloak when an account is created: only what authentication needs. Keycloak
 * stores the credentials (username = normalized phone number, password), the email and the role; the KobaPay id
 * and the phone are kept as attributes so they can be put in the tokens. Names stay in the KobaPay database.
 */
public record NewKeycloakUser(Long userId, String phoneNumber, String email, String password, Role role) {

    @Override
    public String toString() { // never expose the password in logs
        return "NewKeycloakUser[userId=" + userId + ", phoneNumber=" + phoneNumber + ", role=" + role
                + ", password=***]";
    }
}
