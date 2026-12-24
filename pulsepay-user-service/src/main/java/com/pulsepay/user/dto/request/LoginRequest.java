package com.pulsepay.user.dto.request;

import com.pulsepay.user.constants.ValidationConstants;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * DTO carrying email and password credentials for a standard login request.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Schema(description = "Login with email and password")
public record LoginRequest(
        @NotBlank(message = ValidationConstants.EMAIL_REQUIRED)
        @Email(message = ValidationConstants.INVALID_EMAIL)
        @Schema(example = ValidationConstants.EXAMPLE_EMAIL)
        String email,

        @NotBlank(message = ValidationConstants.PASSWORD_REQUIRED)
        @Schema(example = "P@ssw0rd!")
        String password
) {}
