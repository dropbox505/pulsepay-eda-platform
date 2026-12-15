package com.pulsepay.user.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Runtime exception thrown when authentication fails due to invalid credentials, mapped to HTTP 401 Unauthorized.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@ResponseStatus(HttpStatus.UNAUTHORIZED)
public class InvalidCredentialsException extends RuntimeException {

	private static final long serialVersionUID = -1033483605947150605L;

	/** Constructs the exception with the given detail message. */
	public InvalidCredentialsException(String message) {
		super(message);
	}
}
