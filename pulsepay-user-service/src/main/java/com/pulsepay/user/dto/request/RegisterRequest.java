package com.pulsepay.user.dto.request;

import com.pulsepay.user.constants.ValidationConstants;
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
        @NotBlank(message = ValidationConstants.FIRST_NAME_REQUIRED)
        @Size(min = ValidationConstants.NAME_MIN_LENGTH, max = ValidationConstants.NAME_MAX_LENGTH,
                message = ValidationConstants.FIRST_NAME_LENGTH)
        @Schema(example = "John")
        String firstName,

        @NotBlank(message = ValidationConstants.LAST_NAME_REQUIRED)
        @Size(min = ValidationConstants.NAME_MIN_LENGTH, max = ValidationConstants.NAME_MAX_LENGTH,
                message = ValidationConstants.LAST_NAME_LENGTH)
        @Schema(example = "Doe")
        String lastName,

        @NotBlank(message = ValidationConstants.EMAIL_REQUIRED)
        @Email(message = ValidationConstants.INVALID_EMAIL)
        @Schema(example = ValidationConstants.EXAMPLE_EMAIL)
        String email,

        @NotBlank(message = ValidationConstants.PHONE_NUMBER_REQUIRED)
        @Pattern(regexp = ValidationConstants.INDIAN_PHONE_NUMBER_PATTERN,
                message = ValidationConstants.INVALID_PHONE_NUMBER)
        @Schema(example = ValidationConstants.EXAMPLE_PHONE_NUMBER)
        String phoneNumber,

        @NotBlank(message = ValidationConstants.PASSWORD_REQUIRED)
        @Size(min = ValidationConstants.PASSWORD_MIN_LENGTH, max = ValidationConstants.PASSWORD_MAX_LENGTH,
                message = ValidationConstants.PASSWORD_LENGTH)
        @Pattern(
            regexp = ValidationConstants.PASSWORD_PATTERN,
            message = ValidationConstants.PASSWORD_COMPLEXITY
        )
        @Schema(example = "P@ssw0rd!")
        String password
) {}
