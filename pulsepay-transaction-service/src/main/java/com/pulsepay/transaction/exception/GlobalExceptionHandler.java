package com.pulsepay.transaction.exception;

import com.pulsepay.transaction.dto.response.ApiResponse;
import com.pulsepay.transaction.pdf.PdfReceiptService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.HashMap;
import java.util.Map;

/**
 * Global exception handler for the transaction service, mapping domain exceptions to appropriate HTTP error responses.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    /** Handles TransactionNotFoundException and returns a 404 NOT FOUND response. */
    @ExceptionHandler(TransactionNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleNotFound(TransactionNotFoundException ex) {
        log.warn("Transaction not found: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiResponse.error(ex.getMessage()));
    }

    /** Handles DuplicateTransactionException and returns a 409 CONFLICT response. */
    @ExceptionHandler(DuplicateTransactionException.class)
    public ResponseEntity<ApiResponse<Void>> handleDuplicate(DuplicateTransactionException ex) {
        log.warn("Duplicate transaction: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ApiResponse.error(ex.getMessage()));
    }

    /** Handles InsufficientFundsException and returns a 422 UNPROCESSABLE ENTITY response. */
    @ExceptionHandler(InsufficientFundsException.class)
    public ResponseEntity<ApiResponse<Void>> handleInsufficientFunds(InsufficientFundsException ex) {
        log.warn("Insufficient funds: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                .body(ApiResponse.error(ex.getMessage()));
    }

    /** Handles InvalidTransactionStateException and returns a 409 CONFLICT response. */
    @ExceptionHandler(InvalidTransactionStateException.class)
    public ResponseEntity<ApiResponse<Void>> handleInvalidState(InvalidTransactionStateException ex) {
        log.warn("Invalid transaction state: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ApiResponse.error(ex.getMessage()));
    }

    /** Handles TransactionLimitExceededException and returns a 422 UNPROCESSABLE ENTITY response. */
    @ExceptionHandler(TransactionLimitExceededException.class)
    public ResponseEntity<ApiResponse<Void>> handleLimitExceeded(TransactionLimitExceededException ex) {
        log.warn("Transaction limit exceeded: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                .body(ApiResponse.error(ex.getMessage()));
    }

    /** Handles ServiceUnavailableException and returns a 503 SERVICE UNAVAILABLE response. */
    @ExceptionHandler(ServiceUnavailableException.class)
    public ResponseEntity<ApiResponse<Void>> handleServiceUnavailable(ServiceUnavailableException ex) {
        log.error("Service unavailable: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(ApiResponse.error(ex.getMessage()));
    }

    /** Handles bean validation failures and returns a 400 BAD REQUEST with a field-level error map. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Map<String, String>>> handleValidation(
            MethodArgumentNotValidException ex) {
        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getAllErrors().forEach(error -> {
            String fieldName = error instanceof FieldError fieldError
                    ? fieldError.getField()
                    : error.getObjectName();
            errors.put(fieldName, error.getDefaultMessage());
        });
        return ResponseEntity.badRequest()
                .body(ApiResponse.<Map<String, String>>builder()
                        .success(false)
                        .message("Validation failed")
                        .data(errors)
                        .build());
    }

    /** Handles PdfGenerationException and returns a 500 INTERNAL SERVER ERROR response. */
    @ExceptionHandler(PdfReceiptService.PdfGenerationException.class)
    public ResponseEntity<ApiResponse<Void>> handlePdfGeneration(
            PdfReceiptService.PdfGenerationException ex) {
        log.error("PDF generation failed: {}", ex.getMessage(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Failed to generate PDF receipt: " + ex.getMessage()));
    }

    /** Handles all unhandled exceptions as a catch-all and returns a 500 INTERNAL SERVER ERROR response. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleGeneric(Exception ex) {
        log.error("Unexpected error: {}", ex.getMessage(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("An unexpected error occurred. Please try again."));
    }
}
