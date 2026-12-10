package com.example.shop.catalog.port.in;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Read model returned by the catalog use cases.
 */
public record ProductView(UUID id, String sku, String name, BigDecimal price, String currency, String status) {}
