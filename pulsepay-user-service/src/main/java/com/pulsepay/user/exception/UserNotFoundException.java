package com.pulsepay.user.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Runtime exception thrown when a user record cannot be located by ID, email, or phone number, mapped to HTTP 404 Not Found.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class UserNotFoundException extends RuntimeException {
	private static final long serialVersionUID = -8179544089509064779L;

	/** Constructs the exception with the given detail message. */
	public UserNotFoundException(String message) {
		super(message);
	}
}
