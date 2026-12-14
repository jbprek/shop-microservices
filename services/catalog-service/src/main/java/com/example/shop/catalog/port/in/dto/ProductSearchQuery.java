package com.example.shop.catalog.port.in.dto;

import java.util.UUID;

/**
 * Optional filters for listing products. Both {@code null} means all products.
 */
public record ProductSearchQuery(UUID categoryId, UUID subcategoryId) {

	public static ProductSearchQuery all() {
		return new ProductSearchQuery(null, null);
	}

	public boolean isEmpty() {
		return categoryId == null && subcategoryId == null;
	}
}
