package com.example.shop.inventory.port.in.dto;

import java.util.UUID;

/**
 * @param sku {@code null} for items tracked before SKUs were kept
 */
public record StockView(UUID productId, String sku, int onHand, int reserved, int available) {}
