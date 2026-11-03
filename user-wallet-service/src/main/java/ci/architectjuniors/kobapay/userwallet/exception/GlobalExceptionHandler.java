package ci.architectjuniors.kobapay.userwallet.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import ci.architectjuniors.kobapay.common.exception.ApiError;
import ci.architectjuniors.kobapay.common.exception.CommonExceptionHandler;
import jakarta.servlet.http.HttpServletRequest;

/** Common error mapping from kobapay-common, plus the errors specific to authentication. */
@RestControllerAdvice
public class GlobalExceptionHandler extends CommonExceptionHandler {

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ApiError> handleInvalidCredentials(InvalidCredentialsException ex,
            HttpServletRequest req) {
        return build(HttpStatus.UNAUTHORIZED, ex.getMessage(), req, null);
    }
}
