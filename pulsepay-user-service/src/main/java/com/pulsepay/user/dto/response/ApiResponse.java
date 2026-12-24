package com.pulsepay.user.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.pulsepay.user.constants.ApiMessages;
import lombok.Builder;

import java.time.Instant;

/**
 * Generic API response wrapper providing a consistent success/error envelope across all User Service endpoints.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@Builder
public record ApiResponse<T>(
        boolean success,
        String message,
        T data,
        String errorCode,
        Instant timestamp
) {
    /** Creates a successful response with the given message and data payload. */
    public static <T> ApiResponse<T> ok(String message, T data) {
        return ApiResponse.<T>builder()
                .success(true).message(message).data(data).timestamp(Instant.now()).build();
    }

    /** Creates a successful response with the given message and no data payload. */
    public static <T> ApiResponse<T> ok(String message) {
        return ok(message, null);
    }

    /** Creates a successful response with the default message and the given data payload. */
    public static <T> ApiResponse<T> success(T data) {
        return ok(ApiMessages.DEFAULT_SUCCESS, data);
    }

    /** Creates a successful response with the given message and no data payload. */
    public static <T> ApiResponse<T> success(String message) {
        return ok(message, null);
    }

    /** Creates a failed response with the given error message and application error code. */
    public static <T> ApiResponse<T> error(String message, String errorCode) {
        return ApiResponse.<T>builder()
                .success(false).message(message).errorCode(errorCode).timestamp(Instant.now()).build();
    }
}
