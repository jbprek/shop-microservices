package com.example.shop.inventory.domain;

import java.util.Objects;
import java.util.UUID;

import org.jmolecules.ddd.annotation.ValueObject;

/**
 * There is exactly one stock item per product, so the product's id doubles as the stock item's identity.
 */
@ValueObject
public record StockItemId(UUID productId) {

	public StockItemId {
		Objects.requireNonNull(productId, "Product id must not be null");
	}

	@Override
	public String toString() {
		return productId.toString();
	}
}
