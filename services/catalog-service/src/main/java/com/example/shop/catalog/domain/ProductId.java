package com.example.shop.catalog.domain;

import java.util.Objects;
import java.util.UUID;

import org.jmolecules.ddd.types.Identifier;

/**
 * Strongly typed identifier of a {@link Product}.
 */
public record ProductId(UUID value) implements Identifier {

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
