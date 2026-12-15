package com.pulsepay.user.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;

/**
 * DTO returning confirmation details after an OTP has been successfully dispatched to a phone number.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Builder
public record OtpSentResponse(String message, @JsonProperty("phone_number") String phoneNumber,
		@JsonProperty("expires_in") int expiresIn) {
}
