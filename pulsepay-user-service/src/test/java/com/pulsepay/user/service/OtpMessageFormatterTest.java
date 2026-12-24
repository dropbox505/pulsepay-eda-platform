package com.pulsepay.user.service;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OtpMessageFormatterTest {

	private static final String TEMPLATE_SUFFIX = " is your OTP to verify your mobile number with PulsePay. "
			+ "Valid for 5 minutes. Never share this OTP with anyone, including PulsePay representatives. - PulsePay";

	@Test
	void formatsTemplateWithFirstNameAndOtp() {
		assertEquals("Dear Maya, 482901" + TEMPLATE_SUFFIX,
				OtpMessageFormatter.format("Maya", "482901", Duration.ofMinutes(5)));
	}

	@Test
	void defaultsToCustomerWhenNameIsUnavailable() {
		assertEquals("Dear Customer, 482901" + TEMPLATE_SUFFIX,
				OtpMessageFormatter.format(" ", "482901", Duration.ofMinutes(5)));
	}
}
