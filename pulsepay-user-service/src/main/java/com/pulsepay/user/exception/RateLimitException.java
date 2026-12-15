package com.pulsepay.user.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Runtime exception thrown when OTP or API request rate limits are exceeded, mapped to HTTP 429 Too Many Requests.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@ResponseStatus(HttpStatus.TOO_MANY_REQUESTS)
public class RateLimitException extends RuntimeException {
	private static final long serialVersionUID = 2225111778061298697L;

	/** Constructs the exception with the given detail message. */
	public RateLimitException(String message) {
		super(message);
	}
}
