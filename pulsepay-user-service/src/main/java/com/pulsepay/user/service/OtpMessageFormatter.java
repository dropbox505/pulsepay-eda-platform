package com.pulsepay.user.service;

import com.pulsepay.user.constants.ApiMessages;

import java.time.Duration;

final class OtpMessageFormatter {

	private OtpMessageFormatter() {
	}

	static String format(String userName, String otp, Duration otpTtl) {
		String greetingName = userName == null || userName.isBlank()
				? ApiMessages.DEFAULT_CUSTOMER_NAME
				: userName.trim();
		return ApiMessages.OTP_SMS_TEMPLATE.formatted(greetingName, otp, otpTtl.toMinutes());
	}
}
