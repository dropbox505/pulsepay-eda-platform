package com.pulsepay.user.dto.request;

import com.pulsepay.user.constants.ValidationConstants;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * DTO carrying the refresh token used to obtain a new access token and rotate the session.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Schema(description = "Refresh access token request")
public record RefreshTokenRequest(
        @NotBlank(message = ValidationConstants.REFRESH_TOKEN_REQUIRED)
        @Schema(description = "Valid refresh token")
        String refreshToken
) {}
