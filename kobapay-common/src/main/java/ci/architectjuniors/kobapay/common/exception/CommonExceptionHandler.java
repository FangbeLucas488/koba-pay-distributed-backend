package ci.architectjuniors.kobapay.common.exception;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Error mapping shared by all services. It is deliberately NOT annotated with
 * {@code @RestControllerAdvice}: each service declares a small advice class that extends it and adds
 * its own handlers, so the advice is found by component scanning and by {@code @WebMvcTest} slices.
 */

@Slf4j
public abstract class CommonExceptionHandler {
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiError> handleNotFound(ResourceNotFoundException ex, HttpServletRequest req) {
        //log.warn("Resource not found: {} | URI: {}", ex.getMessage(), req.getRequestURI());
        return build(HttpStatus.NOT_FOUND, ex.getMessage(), req, null);
    }

    @ExceptionHandler({ DuplicateResourceException.class, BusinessRuleException.class })
    public ResponseEntity<ApiError> handleConflict(RuntimeException ex, HttpServletRequest req) {
        log.warn("Business conflict: {} | URI: {}", ex.getMessage(), req.getRequestURI());
        return build(HttpStatus.CONFLICT, ex.getMessage(), req, null);
    }

    /** A refused debit is 422 so callers can tell it apart from an outage. */
    @ExceptionHandler(InsufficientBalanceException.class)
    public ResponseEntity<ApiError> handleInsufficientBalance(InsufficientBalanceException ex,
            HttpServletRequest req) {
        log.warn("Insufficient balance: {} | URI: {}", ex.getMessage(), req.getRequestURI());
        return build(HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage(), req, null);
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ApiError> handleOptimisticLock(ObjectOptimisticLockingFailureException ex,
            HttpServletRequest req) {
        log.warn("Optimistic locking failure | URI: {}", req.getRequestURI());
        return build(HttpStatus.CONFLICT, "La ressource a été modifiée simultanément, veuillez réessayer", req, null);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> handleIntegrity(DataIntegrityViolationException ex, HttpServletRequest req) {
        log.warn("Data integrity violation | URI: {}", req.getRequestURI(), ex);
        return build(HttpStatus.CONFLICT, "Violation d'une contrainte d'intégrité (doublon ou référence existante)",
                req, null);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException ex, HttpServletRequest req) {
        Map<String, String> fields = new LinkedHashMap<>();
        for (FieldError fe : ex.getBindingResult().getFieldErrors()) {
            fields.putIfAbsent(fe.getField(), fe.getDefaultMessage());
        }
        log.warn("Request validation failed: {} | URI: {}", fields, req.getRequestURI());
        return build(HttpStatus.BAD_REQUEST, "Données de la requête invalides", req, fields);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadable(HttpMessageNotReadableException ex, HttpServletRequest req) {
        log.warn("Unreadable request body | URI: {}", req.getRequestURI());
        return build(HttpStatus.BAD_REQUEST, "Corps de la requête illisible ou mal formé", req, null);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> handleTypeMismatch(MethodArgumentTypeMismatchException ex,
            HttpServletRequest req) {
        log.warn("Invalid parameter '{}': {} | URI: {}",
                ex.getName(), ex.getValue(), req.getRequestURI());
        return build(HttpStatus.BAD_REQUEST, "Paramètre '%s' invalide".formatted(ex.getName()), req, null);
    }

    @ExceptionHandler(TooManyAttemptsException.class)
    public ResponseEntity<ApiError> handleTooManyAttempts(TooManyAttemptsException ex, HttpServletRequest req) {
        log.warn("Too many attempts: {} | URI: {}", ex.getMessage(), req.getRequestURI());
        ResponseEntity<ApiError> response = build(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage(), req, null);
        return ResponseEntity.status(response.getStatusCode())
                .header(HttpHeaders.RETRY_AFTER, "900")
                .body(response.getBody());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException ex, HttpServletRequest req) {
        log.warn("Access denied | URI: {}", req.getRequestURI());
        return build(HttpStatus.FORBIDDEN, "Accès refusé", req, null);
    }


    /**
     * Handles unexpected exceptions not covered by specific handlers.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleGlobalException(
            Exception ex, HttpServletRequest req) {

        log.error(
                "Unexpected error occurred | Method: {} | URI: {}",req.getMethod(), req.getRequestURI(),
                ex
        );

        return build(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Une erreur interne est survenue",
                req,
                null
        );
    }

    /** Builds the standard error body; service-specific handlers reuse it. */
    protected ResponseEntity<ApiError> build(HttpStatus status, String message, HttpServletRequest req,
            Map<String, String> fieldErrors) {
        ApiError body = new ApiError(Instant.now(), status.value(), status.getReasonPhrase(), message,
                req.getRequestURI(), fieldErrors);
        return ResponseEntity.status(status).body(body);
    }
}
