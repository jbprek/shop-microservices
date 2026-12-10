package com.example.shop.orders.domain;

import java.util.Objects;
import java.util.UUID;

import org.jmolecules.ddd.types.ValueObject;

/**
 * Reference to a product of the catalog context – by identity only, never by object reference, because the product
 * aggregate lives in another bounded context.
 */
public record ProductRef(UUID id) implements ValueObject {

	public ProductRef {
		Objects.requireNonNull(id, "Product id must not be null");
	}
}
