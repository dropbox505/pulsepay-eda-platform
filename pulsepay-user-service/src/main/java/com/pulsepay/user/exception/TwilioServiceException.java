package com.pulsepay.user.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Runtime exception thrown when the Twilio SMS service fails, mapped to HTTP 503 Service Unavailable.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
public class TwilioServiceException extends RuntimeException {
	private static final long serialVersionUID = -2634793213637868599L;

	/** Constructs the exception with a safe detail message. */
	public TwilioServiceException(String message) {
		super(message);
	}

	/** Constructs the exception with the given detail message and root cause. */
	public TwilioServiceException(String message, Throwable cause) {
		super(message, cause);
	}
}
