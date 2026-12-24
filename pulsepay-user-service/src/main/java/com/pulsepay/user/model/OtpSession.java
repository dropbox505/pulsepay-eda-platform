package com.pulsepay.user.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.pulsepay.user.enums.OtpStatus;

import lombok.*;

import java.io.Serializable;
import java.time.Instant;

/**
 * Redis-serialisable domain model representing an active OTP verification session for a phone number.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class OtpSession implements Serializable {
	private static final long serialVersionUID = -6867564649773248102L;
	private String phoneNumber;
	private String userId;
	private String emailAddress;
	private String otpHash;
	private OtpStatus status;
	private Instant sentAt;
	private int attemptCount;
}
