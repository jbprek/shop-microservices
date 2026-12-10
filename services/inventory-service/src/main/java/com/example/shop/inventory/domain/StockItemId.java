package com.example.shop.inventory.domain;

import java.util.Objects;
import java.util.UUID;

import org.jmolecules.ddd.types.Identifier;

/**
 * There is exactly one stock item per product, so the product's id doubles as the stock item's identity.
 */
public record StockItemId(UUID productId) implements Identifier {

	public StockItemId {
		Objects.requireNonNull(productId, "Product id must not be null");
	}

	@Override
	public String toString() {
		return productId.toString();
	}
}
