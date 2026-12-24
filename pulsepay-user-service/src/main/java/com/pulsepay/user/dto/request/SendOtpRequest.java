package com.pulsepay.user.dto.request;

import com.pulsepay.user.constants.ValidationConstants;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * DTO carrying the phone number to which an OTP should be dispatched via SMS.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Schema(description = "Request to send OTP via SMS")
public record SendOtpRequest(
        @NotBlank(message = ValidationConstants.PHONE_NUMBER_REQUIRED)
        @Pattern(regexp = ValidationConstants.INDIAN_PHONE_NUMBER_PATTERN,
                message = ValidationConstants.INVALID_PHONE_NUMBER)
        @Schema(example = ValidationConstants.EXAMPLE_PHONE_NUMBER)
        String phoneNumber
) {}
