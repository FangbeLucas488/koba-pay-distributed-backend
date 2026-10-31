package ci.architectjuniors.kobapay.userwallet.exception;

/**
 * Refresh token inconnu, expiré ou déjà utilisé -> 401.
 * Hérite de InvalidCredentialsException pour réutiliser son handler existant.
 */
public class InvalidRefreshTokenException extends InvalidCredentialsException {
    public InvalidRefreshTokenException() {
        super();
    }
}