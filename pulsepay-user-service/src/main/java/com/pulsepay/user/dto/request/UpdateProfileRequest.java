package com.pulsepay.user.dto.request;

import com.pulsepay.user.constants.ValidationConstants;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

/**
 * DTO carrying optional first name and last name fields for updating an authenticated user's profile.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Schema(description = "Update user profile fields")
public record UpdateProfileRequest(
        @Size(min = ValidationConstants.NAME_MIN_LENGTH, max = ValidationConstants.NAME_MAX_LENGTH,
                message = ValidationConstants.FIRST_NAME_LENGTH)
        @Schema(example = "Jane")
        String firstName,

        @Size(min = ValidationConstants.NAME_MIN_LENGTH, max = ValidationConstants.NAME_MAX_LENGTH,
                message = ValidationConstants.LAST_NAME_LENGTH)
        @Schema(example = "Smith")
        String lastName
) {}
