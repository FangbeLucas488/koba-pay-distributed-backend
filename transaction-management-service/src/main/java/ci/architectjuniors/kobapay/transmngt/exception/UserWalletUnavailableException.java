package ci.architectjuniors.kobapay.transmngt.exception;

import lombok.Getter;

/**
 * user-wallet-service could not respond (unreachable, timeout, 5xx error, or rejected key).
 * <p>
 * For a credit or debit, the outcome is unknown because the operation may have been applied before
 * the service stopped responding. The transaction therefore remains PENDING and can be retried with
 * the same reference, which is idempotent in user-wallet-service.
 */
@Getter
public class UserWalletUnavailableException extends RuntimeException {

    private static final String DEFAULT_MESSAGE = "Le service des portefeuilles est momentanément indisponible, "
            + "veuillez réessayer dans quelques instants";

    /**
     * Returns false for configuration errors such as a rejected key, which should not be retried.
     */
    private final boolean retryable;

    public UserWalletUnavailableException(Throwable cause) {
        this(DEFAULT_MESSAGE, cause, true);
    }

    public UserWalletUnavailableException(String message, Throwable cause, boolean retryable) {
        super(message, cause);
        this.retryable = retryable;
    }
}
