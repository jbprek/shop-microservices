package com.example.shop.catalog.port.in.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record RegisterProductCommand(String sku, String name, BigDecimal price, String currency, UUID categoryId,
		UUID subcategoryId, String imageUrl, String description) {}
