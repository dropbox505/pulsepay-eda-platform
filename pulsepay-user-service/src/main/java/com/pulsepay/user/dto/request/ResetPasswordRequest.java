package com.pulsepay.user.dto.request;

import com.pulsepay.user.constants.ValidationConstants;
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
        @NotBlank(message = ValidationConstants.RESET_TOKEN_REQUIRED)
        @Schema(description = "Token received via email")
        String resetToken,

        @NotBlank(message = ValidationConstants.NEW_PASSWORD_REQUIRED)
        @Size(min = ValidationConstants.PASSWORD_MIN_LENGTH, max = ValidationConstants.PASSWORD_MAX_LENGTH,
                message = ValidationConstants.PASSWORD_LENGTH)
        @Pattern(
            regexp = ValidationConstants.PASSWORD_PATTERN,
            message = ValidationConstants.PASSWORD_COMPLEXITY
        )
        @Schema(example = "NewP@ss1!")
        String newPassword,

        @NotBlank(message = ValidationConstants.CONFIRM_PASSWORD_REQUIRED)
        @Schema(example = "NewP@ss1!")
        String confirmPassword
) {}
