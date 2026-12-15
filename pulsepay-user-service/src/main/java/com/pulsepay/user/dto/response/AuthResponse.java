package com.pulsepay.user.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;

import java.util.List;

/**
 * DTO returning JWT access and refresh tokens along with user information after successful authentication.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Builder
public record AuthResponse(
        @JsonProperty("access_token")  String accessToken,
        @JsonProperty("refresh_token") String refreshToken,
        @JsonProperty("token_type")    String tokenType,
        @JsonProperty("expires_in")    long expiresIn,
        @JsonProperty("user_id")       String userId,
        @JsonProperty("email")         String email,
        @JsonProperty("full_name")     String fullName,
        @JsonProperty("roles")         List<String> roles
) {}
