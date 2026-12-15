package com.pulsepay.user.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * DTO carrying the email address for initiating the forgot-password reset flow.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Schema(description = "Initiate password reset by email")
public record ForgotPasswordRequest(
        @NotBlank(message = "Email is required")
        @Email(message = "Invalid email format")
        @Schema(example = "john.doe@example.com")
        String email
) {}
