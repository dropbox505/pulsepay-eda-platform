package com.pulsepay.user.dto.request;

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
        @NotBlank(message = "Phone number is required")
        @Pattern(regexp = "^\\+91[6-9]\\d{9}$", message = "Phone must be a valid Indian mobile number (e.g. +919876543210)")
        @Schema(example = "+919876543210")
        String phoneNumber
) {}
