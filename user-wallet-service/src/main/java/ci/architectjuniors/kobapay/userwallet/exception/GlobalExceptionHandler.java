package ci.architectjuniors.kobapay.userwallet.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import ci.architectjuniors.kobapay.common.exception.ApiError;
import ci.architectjuniors.kobapay.common.exception.CommonExceptionHandler;
import jakarta.servlet.http.HttpServletRequest;

/** Common error mapping from kobapay-common, plus the errors specific to authentication and Keycloak. */
@RestControllerAdvice
public class GlobalExceptionHandler extends CommonExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ApiError> handleInvalidCredentials(InvalidCredentialsException ex,
            HttpServletRequest req) {
        return build(HttpStatus.UNAUTHORIZED, ex.getMessage(), req, null);
    }

    /** The real cause stays in the logs; the client only learns that authentication is unavailable. */
    @ExceptionHandler(KeycloakException.class)
    public ResponseEntity<ApiError> handleKeycloak(KeycloakException ex, HttpServletRequest req) {
        LOG.error("Keycloak call failed | URI: {} | {}", req.getRequestURI(), ex.getMessage(), ex);
        return build(HttpStatus.SERVICE_UNAVAILABLE,
                "Le service d'authentification est momentanément indisponible", req, null);
    }
}
