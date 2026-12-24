package com.pulsepay.account.exception;

import com.pulsepay.account.constants.ApiMessages;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Centralized exception handler providing consistent JSON error responses for all REST endpoints in the account service.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    // === 404 Not Found ===

    /** Handles AccountNotFoundException and returns a 404 Not Found error response. */
    @ExceptionHandler(AccountNotFoundException.class)
    public ResponseEntity<ApiError> handleAccountNotFound(
            AccountNotFoundException ex, HttpServletRequest request) {
        log.warn("Account not found: {}", ex.getMessage());
        return buildError(HttpStatus.NOT_FOUND, ex.getMessage(), request.getRequestURI());
    }

    /** Handles CustomerNotFoundException and returns a 404 Not Found error response. */
    @ExceptionHandler(CustomerNotFoundException.class)
    public ResponseEntity<ApiError> handleCustomerNotFound(
            CustomerNotFoundException ex, HttpServletRequest request) {
        log.warn("Customer not found: {}", ex.getMessage());
        return buildError(HttpStatus.NOT_FOUND, ex.getMessage(), request.getRequestURI());
    }

    // === 409 Conflict ===

    /** Handles DuplicateAccountException and returns a 409 Conflict error response. */
    @ExceptionHandler(DuplicateAccountException.class)
    public ResponseEntity<ApiError> handleDuplicateAccount(
            DuplicateAccountException ex, HttpServletRequest request) {
        log.warn("Duplicate account: {}", ex.getMessage());
        return buildError(HttpStatus.CONFLICT, ex.getMessage(), request.getRequestURI());
    }

    /** Handles database uniqueness violations and returns a 409 Conflict response instead of a generic 500. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> handleDataIntegrityViolation(
            DataIntegrityViolationException ex, HttpServletRequest request) {
        log.warn("Database integrity violation while processing {}: {}", request.getRequestURI(), ex.getMessage());
        return buildError(HttpStatus.CONFLICT,
            ApiMessages.DATA_INTEGRITY_VIOLATION,
            request.getRequestURI());
    }

    // === 400 Bad Request ===

    @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
    public ResponseEntity<ApiError> handleIllegalState(
            RuntimeException ex, HttpServletRequest request) {
        log.warn("Invalid request to {}: {}", request.getRequestURI(), ex.getMessage());
        HttpStatus status = ex instanceof IllegalStateException
                ? HttpStatus.CONFLICT
                : HttpStatus.BAD_REQUEST;
        return buildError(status, ex.getMessage(), request.getRequestURI());
    }

    /** Handles bean validation failures and returns a 400 Bad Request response with field-level error details. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidationErrors(
            MethodArgumentNotValidException ex, HttpServletRequest request) {
        Map<String, String> fieldErrors = new HashMap<>();
        ex.getBindingResult().getAllErrors().forEach(error -> {
            String fieldName = error instanceof FieldError fieldError ? fieldError.getField() : error.getObjectName();
            String errorMessage = error.getDefaultMessage();
            fieldErrors.put(fieldName, errorMessage);
        });

        String message = ApiMessages.VALIDATION_FAILED_PREFIX + fieldErrors.entrySet().stream()
            .map(e -> e.getKey() + " - " + e.getValue())
            .collect(Collectors.joining("; "));

        log.warn("Validation error: {}", fieldErrors);
        ApiError apiError = new ApiError(
            LocalDateTime.now(),
            HttpStatus.BAD_REQUEST.value(),
            HttpStatus.BAD_REQUEST.getReasonPhrase(),
            message,
            request.getRequestURI(),
            fieldErrors
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(apiError);
    }

    /** Handles constraint violation exceptions and returns a 400 Bad Request response. */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiError> handleConstraintViolation(
            ConstraintViolationException ex, HttpServletRequest request) {
        Map<String, String> violations = ex.getConstraintViolations().stream()
            .collect(Collectors.toMap(
                v -> v.getPropertyPath().toString(),
                ConstraintViolation::getMessage,
                (existing, replacement) -> existing
            ));

        String message = ApiMessages.CONSTRAINT_VIOLATION_PREFIX + violations.entrySet().stream()
            .map(e -> e.getKey() + " - " + e.getValue())
            .collect(Collectors.joining("; "));

        log.warn("Constraint violation: {}", violations);
        return buildError(HttpStatus.BAD_REQUEST, message, request.getRequestURI());
    }

    // === 403 Forbidden ===

    /** Handles access denied exceptions and returns a 403 Forbidden error response. */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> handleAccessDenied(
            AccessDeniedException ex, HttpServletRequest request) {
        log.warn("Access denied to: {}", request.getRequestURI());
        return buildError(HttpStatus.FORBIDDEN, ApiMessages.ACCESS_DENIED, request.getRequestURI());
    }

    // === 500 Internal Server Error ===

    /** Catches all unhandled exceptions and returns a 500 Internal Server Error response. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleGenericException(
            Exception ex, HttpServletRequest request) {
        log.error("Unexpected error processing request to: {}", request.getRequestURI(), ex);
        return buildError(HttpStatus.INTERNAL_SERVER_ERROR,
            ApiMessages.UNEXPECTED_ERROR,
            request.getRequestURI());
    }

    /** Constructs a standardized ApiError response entity for the given HTTP status, message, and request path. */
    private ResponseEntity<ApiError> buildError(HttpStatus status, String message, String path) {
        ApiError apiError = new ApiError(
            LocalDateTime.now(),
            status.value(),
            status.getReasonPhrase(),
            message,
            path,
            null
        );
        return ResponseEntity.status(status).body(apiError);
    }

    public record ApiError(
        LocalDateTime timestamp,
        int status,
        String error,
        String message,
        String path,
        Map<String, String> fieldErrors
    ) {}
}
