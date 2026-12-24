package com.pulsepay.user.dto.request;

import com.pulsepay.user.constants.ValidationConstants;
import com.pulsepay.user.constants.OtpConstants;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "Request to verify an email address using an OTP")
public record VerifyEmailOtpRequest(
        @NotBlank(message = ValidationConstants.EMAIL_REQUIRED)
        @Email(message = ValidationConstants.INVALID_EMAIL)
        @Schema(example = ValidationConstants.EXAMPLE_EMAIL)
        String email,

        @NotBlank(message = ValidationConstants.OTP_REQUIRED)
        @Size(min = OtpConstants.CODE_LENGTH, max = OtpConstants.CODE_LENGTH)
        @Pattern(regexp = ValidationConstants.OTP_DIGITS_PATTERN,
                message = ValidationConstants.OTP_DIGITS_ONLY)
        @Schema(example = ValidationConstants.EXAMPLE_OTP)
        String otpCode
) {}
