package com.pulsepay.user.dto.request;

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
        @NotBlank(message = "Email is required")
        @Email(message = "Invalid email format")
        @Schema(example = "john.doe@example.com")
        String email,

        @NotBlank(message = "Password is required")
        @Schema(example = "P@ssw0rd!")
        String password
) {}
