package ci.architectjuniors.kobapay.userwallet.service.keycloak;

import ci.architectjuniors.kobapay.common.security.Role;

/**
 * What KobaPay hands over to Keycloak when an account is created: only what authentication needs
 * (username = normalized phone number, email, password, role). Names stay in the KobaPay database.
 * The KobaPay id does not exist yet at this point: it is sent afterwards, see {@link KeycloakAdminClient#updateUser}.
 */
public record NewKeycloakUser(String phoneNumber, String email, String password, Role role) {

    @Override
    public String toString() { // never expose the password in logs
        return "NewKeycloakUser[phoneNumber=" + phoneNumber + ", role=" + role + ", password=***]";
    }
}
