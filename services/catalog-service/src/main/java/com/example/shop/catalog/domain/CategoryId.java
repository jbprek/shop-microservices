package com.example.shop.catalog.domain;

import java.util.Objects;
import java.util.UUID;

import org.jmolecules.ddd.annotation.ValueObject;

/**
 * Strongly typed identifier of a {@link Category}.
 */
@ValueObject
public record CategoryId(UUID value) {

	public CategoryId {
		Objects.requireNonNull(value, "Category id must not be null");
	}

	public static CategoryId newId() {
		return new CategoryId(UUID.randomUUID());
	}

	@Override
	public String toString() {
		return value.toString();
	}
}
