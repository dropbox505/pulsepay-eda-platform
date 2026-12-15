package com.pulsepay.user.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * DTO carrying the current password and new password fields for a change-password request.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Schema(description = "Change password for authenticated user")
public record ChangePasswordRequest(
        @NotBlank(message = "Current password is required")
        @Schema(description = "User's current password")
        String currentPassword,

        @NotBlank(message = "New password is required")
        @Size(min = 8, max = 128, message = "Password must be 8-128 characters")
        @Pattern(
            regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&]).+$",
            message = "Password must contain uppercase, lowercase, digit, and special character"
        )
        @Schema(example = "NewP@ss1!")
        String newPassword,

        @NotBlank(message = "Confirm password is required")
        @Schema(example = "NewP@ss1!")
        String confirmPassword
) {}
