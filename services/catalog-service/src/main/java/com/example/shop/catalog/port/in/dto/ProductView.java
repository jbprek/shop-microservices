package com.example.shop.catalog.port.in.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Read model returned by the catalog use cases.
 *
 * @param categoryId the product's leaf category
 * @param categoryPath the categories from the root down to {@code categoryId}
 * @param categoryPathName the path for display, e.g. {@code Hardware > Peripherals > Input devices > Mouse}
 */
public record ProductView(UUID id, String sku, String name, BigDecimal price, String currency, String status,
		UUID categoryId, List<CategoryRef> categoryPath, String categoryPathName, String imageUrl,
		String description) {}
