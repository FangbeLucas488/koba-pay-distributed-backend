package ci.architectjuniors.kobapay.userwallet.exception;

/**
 * Keycloak could not be reached or answered with something unexpected (outage, wrong client secret, realm
 * not imported...). Never caused by the end user, hence mapped to HTTP 503.
 */
public class KeycloakException extends RuntimeException {

    public KeycloakException(String message, Throwable cause) {
        super(message, cause);
    }
}
