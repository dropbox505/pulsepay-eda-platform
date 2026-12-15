package com.pulsepay.user.dto.request;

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
        @NotBlank(message = "Phone number is required")
        @Pattern(regexp = "^\\+91[6-9]\\d{9}$", message = "Phone must be a valid Indian mobile number (e.g. +919876543210)")
        @Schema(example = "+919876543210")
        String phoneNumber,

        @NotBlank(message = "OTP code is required")
        @Size(min = 4, max = 8)
        @Pattern(regexp = "^\\d+$", message = "OTP must contain only digits")
        @Schema(example = "123456")
        String otpCode
) {}
