package com.pulsepay.user.service;

import com.pulsepay.user.constants.ApiMessages;
import com.pulsepay.user.constants.ResilienceConstants;
import com.pulsepay.user.constants.TwilioConstants;
import com.pulsepay.user.config.TwilioConfig;
import com.pulsepay.user.exception.OtpException;
import com.pulsepay.user.exception.TwilioServiceException;
import com.twilio.exception.ApiException;
import com.twilio.rest.api.v2010.account.Message;
import com.twilio.rest.api.v2010.account.MessageCreator;
import com.twilio.type.PhoneNumber;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class TwilioSmsService {

	private final TwilioConfig twilioConfig;

	@Value("${twilio.messaging-service-sid}")
	private String messagingServiceSid;

	@Value("${twilio.from-number}")
	private String fromNumber;

	@CircuitBreaker(name = ResilienceConstants.TWILIO_SMS_CIRCUIT_BREAKER)
	public void sendOtp(String phoneNumber, String messageBody) {
		if (twilioConfig.isMockEnabled()) {
			log.info("OTP SMS delivery skipped because Twilio is in mock mode");
			return;
		}

		if (messagingServiceSid.isBlank() && fromNumber.isBlank()) {
			throw new TwilioServiceException(ApiMessages.SMS_SENDER_NOT_CONFIGURED);
		}

		try {
			PhoneNumber recipient = new PhoneNumber(phoneNumber);
			MessageCreator creator;
			if (!messagingServiceSid.isBlank()) {
				creator = Message.creator(recipient, messagingServiceSid, messageBody);
			} else {
				creator = Message.creator(recipient, new PhoneNumber(fromNumber), messageBody);
			}
			Message message = creator.create();
			log.info("OTP SMS dispatched with SID={}, messageBody={}", message.getSid(), messageBody);
		} catch (ApiException ex) {
			log.error("Twilio SMS delivery failed (code={}, status={})", ex.getCode(), ex.getStatusCode());
			if (ex.getCode() == TwilioConstants.INVALID_PHONE_NUMBER_ERROR_CODE) {
				throw new OtpException(ApiMessages.INVALID_PHONE_FORMAT);
			}
			throw new TwilioServiceException(ApiMessages.SMS_DELIVERY_FAILED);
		}
	}
}
