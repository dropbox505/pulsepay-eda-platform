package com.pulsepay.user.dto.request;

import com.pulsepay.user.constants.ValidationConstants;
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
        @NotBlank(message = ValidationConstants.EMAIL_REQUIRED)
        @Email(message = ValidationConstants.INVALID_EMAIL)
        @Schema(example = ValidationConstants.EXAMPLE_EMAIL)
        String email
) {}
