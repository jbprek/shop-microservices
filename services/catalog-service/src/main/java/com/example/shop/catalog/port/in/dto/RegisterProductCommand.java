package com.example.shop.catalog.port.in.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * @param categoryId the leaf category the product belongs to (required)
 */
public record RegisterProductCommand(String sku, String name, BigDecimal price, String currency, UUID categoryId,
		String imageUrl, String description) {}
