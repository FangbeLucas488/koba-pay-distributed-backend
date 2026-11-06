package ci.architectjuniors.kobapay.transmngt.exception;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import ci.architectjuniors.kobapay.common.exception.ApiError;
import ci.architectjuniors.kobapay.common.exception.CommonExceptionHandler;
import jakarta.servlet.http.HttpServletRequest;

/** Common error mapping from kobapay-common, plus the outage of user-wallet-service. */
@RestControllerAdvice
public class GlobalExceptionHandler extends CommonExceptionHandler {

    /**
     * user-wallet-service is unavailable. A credit or debit may have been applied, so the transaction
     * remains PENDING and can safely be retried with the same reference.
     */
    @ExceptionHandler(UserWalletUnavailableException.class)
    public ResponseEntity<ApiError> handleWalletServiceUnavailable(UserWalletUnavailableException ex,
            HttpServletRequest req) {
        ResponseEntity<ApiError> response = build(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage(), req, null);
        return ResponseEntity.status(response.getStatusCode())
                .header(HttpHeaders.RETRY_AFTER, "5")
                .body(response.getBody());
    }
}
