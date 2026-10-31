package ci.architectjuniors.kobapay.transmngt.exception;

import lombok.Getter;

/**
 * user-wallet-service n'a pas pu répondre (injoignable, délai dépassé, erreur 5xx, clé refusée).
 * <p>
 * Attention : pour un crédit ou un débit, cette exception signifie "résultat inconnu" (le service a
 * peut-être appliqué l'opération avant de ne plus répondre). Il ne faut donc jamais conclure que
 * "rien n'a bougé" : la ligne de transaction reste PENDING et sera rejouée avec la même référence
 * (idempotente côté user-wallet-service).
 */
@Getter
public class UserWalletUnavailableException extends RuntimeException {

    private static final String DEFAULT_MESSAGE = "Le service des portefeuilles est momentanément indisponible, "
            + "veuillez réessayer dans quelques instants";

    /** Faux pour une erreur de configuration (clé refusée) : réessayer ne servirait à rien. */
    private final boolean retryable;

    public UserWalletUnavailableException(Throwable cause) {
        this(DEFAULT_MESSAGE, cause, true);
    }

    public UserWalletUnavailableException(String message, Throwable cause, boolean retryable) {
        super(message, cause);
        this.retryable = retryable;
    }
}
