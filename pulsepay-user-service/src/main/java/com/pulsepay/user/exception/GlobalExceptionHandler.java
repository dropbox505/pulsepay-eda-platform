package com.pulsepay.user.exception;

import com.pulsepay.user.dto.response.ApiResponse;
import com.pulsepay.user.constants.ApiErrorCodes;
import com.pulsepay.user.constants.ApiMessages;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.stream.Collectors;

/**
 * Global exception handler that maps application and Spring exceptions to consistent API error responses.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** Handles bean validation failures and returns a 400 response with field error messages. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidation(MethodArgumentNotValidException ex) {
        String msg = ex.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage).collect(Collectors.joining("; "));
        return ResponseEntity.badRequest().body(ApiResponse.error(msg, ApiErrorCodes.VALIDATION_ERROR));
    }

    /** Handles constraint violation exceptions and returns a 400 response with violation details. */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleConstraint(ConstraintViolationException ex) {
        return ResponseEntity.badRequest().body(ApiResponse.error(ex.getMessage(), ApiErrorCodes.VALIDATION_ERROR));
    }

    /** Handles duplicate user registration attempts and returns a 409 Conflict response. */
    @ExceptionHandler(UserAlreadyExistsException.class)
    public ResponseEntity<ApiResponse<Void>> handleUserExists(UserAlreadyExistsException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ApiResponse.error(ex.getMessage(), ApiErrorCodes.USER_ALREADY_EXISTS));
    }

    /** Handles user-not-found scenarios and returns a 404 Not Found response. */
    @ExceptionHandler(UserNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleUserNotFound(UserNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiResponse.error(ex.getMessage(), ApiErrorCodes.USER_NOT_FOUND));
    }

    /** Handles invalid credential exceptions and returns a 401 Unauthorized response. */
    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ApiResponse<Void>> handleInvalidCreds(InvalidCredentialsException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ApiResponse.error(ex.getMessage(), ApiErrorCodes.INVALID_CREDENTIALS));
    }

    /** Handles OTP verification failures and returns a 400 Bad Request response. */
    @ExceptionHandler(OtpException.class)
    public ResponseEntity<ApiResponse<Void>> handleOtp(OtpException ex) {
        return ResponseEntity.badRequest().body(ApiResponse.error(ex.getMessage(), ApiErrorCodes.OTP_ERROR));
    }

    /** Handles OTP rate-limit breaches and returns a 429 Too Many Requests response. */
    @ExceptionHandler(RateLimitException.class)
    public ResponseEntity<ApiResponse<Void>> handleRateLimit(RateLimitException ex) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .body(ApiResponse.error(ex.getMessage(), ApiErrorCodes.RATE_LIMIT_EXCEEDED));
    }

    /** Handles invalid or expired token exceptions and returns a 401 Unauthorized response. */
    @ExceptionHandler(InvalidTokenException.class)
    public ResponseEntity<ApiResponse<Void>> handleInvalidToken(InvalidTokenException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ApiResponse.error(ex.getMessage(), ApiErrorCodes.INVALID_TOKEN));
    }

    /** Handles Twilio service errors and returns a 503 Service Unavailable response. */
    @ExceptionHandler(TwilioServiceException.class)
    public ResponseEntity<ApiResponse<Void>> handleTwilio(TwilioServiceException ex) {
        log.error("Twilio error: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(ApiResponse.error(ApiMessages.SMS_TEMPORARILY_UNAVAILABLE, ApiErrorCodes.TWILIO_ERROR));
    }

    /** Handles mail delivery failures without exposing provider details or message content. */
    @ExceptionHandler(EmailDeliveryException.class)
    public ResponseEntity<ApiResponse<Void>> handleEmailDelivery(EmailDeliveryException ex) {
        log.error("Email OTP delivery failed");
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(ApiResponse.error(ApiMessages.EMAIL_TEMPORARILY_UNAVAILABLE,
                        ApiErrorCodes.EMAIL_DELIVERY_FAILED));
    }

    /** Handles expired JWT access token exceptions and returns a 401 Unauthorized response. */
    @ExceptionHandler(ExpiredJwtException.class)
    public ResponseEntity<ApiResponse<Void>> handleExpiredJwt(ExpiredJwtException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ApiResponse.error(ApiMessages.ACCESS_TOKEN_EXPIRED, ApiErrorCodes.TOKEN_EXPIRED));
    }

    /** Handles general JWT parsing and signature exceptions and returns a 401 Unauthorized response. */
    @ExceptionHandler(JwtException.class)
    public ResponseEntity<ApiResponse<Void>> handleJwt(JwtException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ApiResponse.error(ApiMessages.INVALID_TOKEN, ApiErrorCodes.INVALID_TOKEN));
    }

    /** Handles Spring Security authentication exceptions and returns a 401 Unauthorized response. */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiResponse<Void>> handleAuth(AuthenticationException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ApiResponse.error(ApiMessages.AUTHENTICATION_REQUIRED, ApiErrorCodes.UNAUTHENTICATED));
    }

    /** Handles access-denied exceptions and returns a 403 Forbidden response. */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Void>> handleAccess(AccessDeniedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ApiResponse.error(ApiMessages.ACCESS_DENIED, ApiErrorCodes.FORBIDDEN));
    }

    /** Handles illegal argument exceptions and returns a 400 Bad Request response. */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiResponse<Void>> handleIllegalArg(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(ApiResponse.error(ex.getMessage(), ApiErrorCodes.BAD_REQUEST));
    }

    /** Catches all unhandled exceptions and returns a 500 Internal Server Error response. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleGeneric(Exception ex) {
        log.error("Unhandled exception: {}", ex.getMessage(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error(ApiMessages.UNEXPECTED_ERROR, ApiErrorCodes.INTERNAL_ERROR));
    }
}
