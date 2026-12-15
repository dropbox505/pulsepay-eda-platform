package com.pulsepay.user.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * DTO carrying the one-time reset token and new password for completing a password reset.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Schema(description = "Reset password with token")
public record ResetPasswordRequest(
        @NotBlank(message = "Reset token is required")
        @Schema(description = "Token received via email")
        String resetToken,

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
