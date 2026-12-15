package com.pulsepay.user.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Runtime exception thrown for OTP-related failures such as invalid or expired codes, mapped to HTTP 400 Bad Request.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@ResponseStatus(HttpStatus.BAD_REQUEST)
public class OtpException extends RuntimeException {
	private static final long serialVersionUID = -1561502373165135848L;

	/** Constructs the exception with the given detail message. */
	public OtpException(String message) {
		super(message);
	}
}
