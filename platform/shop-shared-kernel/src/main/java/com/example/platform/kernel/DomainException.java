package com.example.platform.kernel;

/**
 * A business rule was violated. Services map it to HTTP {@code 422}.
 */
public class DomainException extends RuntimeException {

	public DomainException(String message) {
		super(message);
	}
}
