package ci.architectjuniors.kobapay.userwallet.exception;

public class TooManyAttemptsException extends RuntimeException {
    public TooManyAttemptsException() {
        super("Trop de tentatives. Réessayez dans 15 minutes.");
    }
}
