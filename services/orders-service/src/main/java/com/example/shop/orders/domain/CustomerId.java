package com.example.shop.orders.domain;

import org.jmolecules.ddd.types.ValueObject;

/**
 * Reference to a customer. Customers are managed elsewhere (e.g. an identity provider), so the order only keeps an
 * opaque identifier.
 */
public record CustomerId(String value) implements ValueObject {

	public CustomerId {

		if (value == null || value.isBlank()) {
			throw new IllegalArgumentException("Customer id must not be blank");
		}

		if (value.length() > 64) {
			throw new IllegalArgumentException("Customer id must not exceed 64 characters");
		}

		value = value.strip();
	}
}
