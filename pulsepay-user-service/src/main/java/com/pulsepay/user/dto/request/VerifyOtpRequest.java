package com.pulsepay.user.dto.request;

import com.pulsepay.user.constants.ValidationConstants;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

/**
 * DTO carrying the phone number and OTP code for OTP verification and login.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Schema(description = "Request to verify OTP and authenticate")
public record VerifyOtpRequest(
        @NotBlank(message = ValidationConstants.PHONE_NUMBER_REQUIRED)
        @Pattern(regexp = ValidationConstants.INDIAN_PHONE_NUMBER_PATTERN,
                message = ValidationConstants.INVALID_PHONE_NUMBER)
        @Schema(example = ValidationConstants.EXAMPLE_PHONE_NUMBER)
        String phoneNumber,

        @NotBlank(message = ValidationConstants.OTP_REQUIRED)
        @Size(min = ValidationConstants.OTP_MIN_LENGTH, max = ValidationConstants.OTP_MAX_LENGTH)
        @Pattern(regexp = ValidationConstants.OTP_DIGITS_PATTERN,
                message = ValidationConstants.OTP_DIGITS_ONLY)
        @Schema(example = ValidationConstants.EXAMPLE_OTP)
        String otpCode
) {}
