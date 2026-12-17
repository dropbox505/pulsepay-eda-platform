package com.pulsepay.user.service;

import com.pulsepay.user.config.TwilioConfig;
import com.pulsepay.user.exception.OtpException;
import com.pulsepay.user.exception.TwilioServiceException;
import com.twilio.exception.ApiException;
import com.twilio.rest.verify.v2.service.Verification;
import com.twilio.rest.verify.v2.service.VerificationCheck;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Service integrating with the Twilio Verify API to send and check OTP codes via SMS, with mock mode support.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TwilioVerifyService {

	@Value("${twilio.verify.service-sid}")
	private String verifyServiceSid;

	private final TwilioConfig twilioConfig;

	/** Sends an OTP to the given phone number via Twilio Verify and returns the verification SID. */
	@CircuitBreaker(name = "twilio-verify")
	public String sendOtp(String phoneNumber) {
		if (twilioConfig.isMockEnabled()) {
			log.info("[MOCK] OTP sent to {} — use code 123456", phoneNumber);
			return "MOCK_SID_" + System.currentTimeMillis();
		}
		try {
			Verification v = Verification.creator(verifyServiceSid, phoneNumber, "sms").create();
			log.info("OTP dispatched SID={}", v.getSid());
			return v.getSid();
		} catch (ApiException e) {
			if (e.getCode() == 60200)
				throw new OtpException("Invalid phone number format");
			throw new TwilioServiceException("Failed to send OTP: " + e.getMessage(), e);
		}
	}

	/** Verifies the OTP code for the phone number via Twilio Verify and returns true if approved. */
	@CircuitBreaker(name = "twilio-verify")
	public boolean verifyOtp(String phoneNumber, String code) {
		if (twilioConfig.isMockEnabled()) {
			return "123456".equals(code);
		}
		try {
			VerificationCheck check = VerificationCheck.creator(verifyServiceSid).setTo(phoneNumber).setCode(code)
					.create();
			return "approved".equalsIgnoreCase(check.getStatus().toString());
		} catch (ApiException e) {
			if (e.getCode() == 60202)
				throw new OtpException("Maximum verification attempts exceeded. Request a new OTP.");
			if (e.getCode() == 20404)
				throw new OtpException("OTP has expired. Please request a new one.");
			throw new TwilioServiceException("Failed to verify OTP: " + e.getMessage(), e);
		}
	}
}
