package com.example.shop.catalog.port.in.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Read model returned by the catalog use cases.
 */
public record ProductView(UUID id, String sku, String name, BigDecimal price, String currency, String status,
		UUID categoryId, UUID subcategoryId, String imageUrl, String description) {}
