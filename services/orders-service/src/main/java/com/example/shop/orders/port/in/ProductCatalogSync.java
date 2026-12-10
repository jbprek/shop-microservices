package com.example.shop.orders.port.in;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Keeps the local product replica in sync with the catalog. Driven by catalog events.
 */
public interface ProductCatalogSync {

	void productRegistered(UUID productId, String name, BigDecimal price, String currency);

	void priceChanged(UUID productId, BigDecimal price, String currency);

	void productDiscontinued(UUID productId);
}
