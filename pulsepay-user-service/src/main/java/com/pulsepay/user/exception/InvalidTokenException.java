package com.pulsepay.user.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Runtime exception thrown when a provided JWT or refresh token is invalid or expired, mapped to HTTP 401 Unauthorized.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@ResponseStatus(HttpStatus.UNAUTHORIZED)
public class InvalidTokenException extends RuntimeException {

	private static final long serialVersionUID = 6730443532187245708L;

	/** Constructs the exception with the given detail message. */
	public InvalidTokenException(String message) {
		super(message);
	}
}
