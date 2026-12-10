package com.example.platform.kernel;

/**
 * A requested aggregate does not exist. Services map it to HTTP {@code 404}.
 */
public class ResourceNotFoundException extends RuntimeException {

	public ResourceNotFoundException(String message) {
		super(message);
	}
}
