package com.pulsepay.user.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

/**
 * DTO carrying new user registration data including name, email, phone number, and password.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Schema(description = "New user registration request")
public record RegisterRequest(
        @NotBlank(message = "First name is required")
        @Size(min = 2, max = 100, message = "First name must be 2-100 characters")
        @Schema(example = "John")
        String firstName,

        @NotBlank(message = "Last name is required")
        @Size(min = 2, max = 100, message = "Last name must be 2-100 characters")
        @Schema(example = "Doe")
        String lastName,

        @NotBlank(message = "Email is required")
        @Email(message = "Invalid email format")
        @Schema(example = "john.doe@example.com")
        String email,

        @NotBlank(message = "Phone number is required")
        @Pattern(regexp = "^\\+91[6-9]\\d{9}$", message = "Phone must be a valid Indian mobile number (e.g. +919876543210)")
        @Schema(example = "+919876543210")
        String phoneNumber,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 128, message = "Password must be 8-128 characters")
        @Pattern(
            regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&]).+$",
            message = "Password must contain uppercase, lowercase, digit, and special character"
        )
        @Schema(example = "P@ssw0rd!")
        String password
) {}
