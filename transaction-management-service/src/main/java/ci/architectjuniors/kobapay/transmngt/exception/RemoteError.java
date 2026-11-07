package ci.architectjuniors.kobapay.transmngt.exception;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Error body returned by user-wallet-service; only its message is used here.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record RemoteError(String message) {
}
