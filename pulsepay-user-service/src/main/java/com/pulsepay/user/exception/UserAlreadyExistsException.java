package com.pulsepay.user.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Runtime exception thrown when a user attempts to register with an already-used email or phone number, mapped to HTTP 409 Conflict.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@ResponseStatus(HttpStatus.CONFLICT)
public class UserAlreadyExistsException extends RuntimeException {
	private static final long serialVersionUID = 3169217276706293578L;

	/** Constructs the exception with the given detail message. */
	public UserAlreadyExistsException(String message) {
		super(message);
	}
}
