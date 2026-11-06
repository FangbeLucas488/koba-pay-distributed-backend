package ci.architectjuniors.kobapay.userwallet.exception;

/**
 * Represents an unknown, expired, revoked or already-used refresh token and maps it to HTTP 401.
 * Extends InvalidCredentialsException to reuse its existing handler.
 */
public class InvalidRefreshTokenException extends InvalidCredentialsException {
    public InvalidRefreshTokenException() {
        super();
    }
}
