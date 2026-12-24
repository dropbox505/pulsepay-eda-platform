package com.pulsepay.user.dto.request;

import com.pulsepay.user.constants.ValidationConstants;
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
        @NotBlank(message = ValidationConstants.CURRENT_PASSWORD_REQUIRED)
        @Schema(description = "User's current password")
        String currentPassword,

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
