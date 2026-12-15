package com.pulsepay.user.dto.request;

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
        @Size(min = 2, max = 100, message = "First name must be 2-100 characters")
        @Schema(example = "Jane")
        String firstName,

        @Size(min = 2, max = 100, message = "Last name must be 2-100 characters")
        @Schema(example = "Smith")
        String lastName
) {}
