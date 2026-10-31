package ci.architectjuniors.kobapay.transmngt.exception;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Corps d'erreur renvoyé par user-wallet-service (son {@code ApiError}) : seul le message nous sert. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record RemoteError(String message) {
}
