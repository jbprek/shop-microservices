package com.example.platform.kernel;

/**
 * Which page of a result to read: zero-based {@code page} of {@code size} elements.
 * <p>
 * Part of the Shared Kernel so that ports can page results without depending on Spring Data.
 */
public record PageRequest(int page, int size) {

	public static final int DEFAULT_SIZE = 20;
	public static final int MAX_SIZE = 100;

	public PageRequest {

		if (page < 0) {
			throw new IllegalArgumentException("Page must not be negative but was " + page);
		}

		if (size < 1 || size > MAX_SIZE) {
			throw new IllegalArgumentException("Page size must be between 1 and %d but was %d".formatted(MAX_SIZE,
					size));
		}
	}

	public static PageRequest of(int page, int size) {
		return new PageRequest(page, size);
	}

	public static PageRequest first() {
		return new PageRequest(0, DEFAULT_SIZE);
	}

	/** Index of the first element of this page within the whole result. */
	public long offset() {
		return (long) page * size;
	}
}
