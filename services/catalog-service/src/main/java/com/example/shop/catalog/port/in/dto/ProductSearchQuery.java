package com.example.shop.catalog.port.in.dto;

import java.util.UUID;

/**
 * Optional filters for listing products.
 *
 * @param categoryId products in this category or any category below it; {@code null} for all products
 */
public record ProductSearchQuery(UUID categoryId) {

	public static ProductSearchQuery all() {
		return new ProductSearchQuery(null);
	}

	public boolean isEmpty() {
		return categoryId == null;
	}
}
