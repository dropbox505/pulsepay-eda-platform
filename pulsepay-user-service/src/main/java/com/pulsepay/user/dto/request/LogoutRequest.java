package com.pulsepay.user.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * DTO carrying an optional refresh token to revoke during the logout operation.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Schema(description = "Logout request")
public record LogoutRequest(
        @Schema(description = "Refresh token to revoke (optional)")
        String refreshToken
) {}
