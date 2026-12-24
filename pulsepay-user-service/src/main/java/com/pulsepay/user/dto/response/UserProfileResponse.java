package com.pulsepay.user.dto.response;

import com.pulsepay.user.constants.PrivacyConstants;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.pulsepay.user.entity.User;

import lombok.Builder;

import java.time.Instant;

/**
 * DTO returning the authenticated user's profile details with phone number masking applied.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Builder
public record UserProfileResponse(String id, @JsonProperty("first_name") String firstName,
		@JsonProperty("last_name") String lastName, @JsonProperty("full_name") String fullName, String email,
		@JsonProperty("phone_number") String phoneNumber, String status,
		@JsonProperty("email_verified") boolean emailVerified, @JsonProperty("phone_verified") boolean phoneVerified,
		@JsonProperty("created_at") Instant createdAt, @JsonProperty("last_login_at") Instant lastLoginAt) {
	/** Builds a UserProfileResponse from a User entity, masking the phone number. */
	public static UserProfileResponse from(User user) {
		return UserProfileResponse.builder().id(user.getId()).firstName(user.getFirstName())
				.lastName(user.getLastName()).fullName(user.getFullName()).email(user.getEmail())
				.phoneNumber(maskPhone(user.getPhoneNumber())).status(user.getStatus().name())
				.emailVerified(user.isEmailVerified()).phoneVerified(user.isPhoneVerified())
				.createdAt(user.getCreatedAt()).lastLoginAt(user.getLastLoginAt()).build();
	}

	/** Masks all but the last four digits of a phone number for privacy. */
	private static String maskPhone(String phone) {
		if (phone == null || phone.length() <= PrivacyConstants.VISIBLE_PHONE_NUMBER_SUFFIX_LENGTH)
			return PrivacyConstants.MASKED_PHONE_NUMBER;
		return "*".repeat(phone.length() - PrivacyConstants.VISIBLE_PHONE_NUMBER_SUFFIX_LENGTH)
				+ phone.substring(phone.length() - PrivacyConstants.VISIBLE_PHONE_NUMBER_SUFFIX_LENGTH);
	}
}
