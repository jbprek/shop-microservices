package com.example.shop.orders.domain;

import java.util.Objects;
import java.util.UUID;

import org.jmolecules.ddd.annotation.ValueObject;

/**
 * Reference to a product of the catalog context – by identity only, never by object reference, because the product
 * aggregate lives in another bounded context.
 */
@ValueObject
public record ProductRef(UUID id) {

	public ProductRef {
		Objects.requireNonNull(id, "Product id must not be null");
	}
}
