package com.example.shop.orders.domain;

import org.jmolecules.ddd.types.ValueObject;

/**
 * Number of units ordered: 1 to {@value #MAX}.
 */
public record Quantity(int value) implements ValueObject {

	public static final int MAX = 999;

	public Quantity {

		if (value < 1 || value > MAX) {
			throw new IllegalArgumentException("Quantity must be between 1 and %d but was %d".formatted(MAX, value));
		}
	}

	public Quantity plus(Quantity other) {
		return new Quantity(value + other.value);
	}
}
