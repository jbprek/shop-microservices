package com.example.shop.catalog.domain;

import java.util.Objects;
import java.util.UUID;

import org.jmolecules.ddd.annotation.ValueObject;

/**
 * Strongly typed identifier of a {@link Product}.
 */
@ValueObject
public record ProductId(UUID value) {

	public ProductId {
		Objects.requireNonNull(value, "Product id must not be null");
	}

	public static ProductId newId() {
		return new ProductId(UUID.randomUUID());
	}

	@Override
	public String toString() {
		return value.toString();
	}
}
