package com.pulsepay.user.dto.request;

import com.pulsepay.user.constants.ValidationConstants;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Request to send an email verification OTP")
public record SendEmailOtpRequest(
        @NotBlank(message = ValidationConstants.EMAIL_REQUIRED)
        @Email(message = ValidationConstants.INVALID_EMAIL)
        @Schema(example = ValidationConstants.EXAMPLE_EMAIL)
        String email
) {}
