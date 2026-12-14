package com.example.shop.orders.port.out.dto;

import java.util.UUID;

import com.example.platform.kernel.Money;

/**
 * Orders' local, read-only copy of what it needs to know about a catalog product. Kept up to date from catalog
 * events (event-carried state transfer), so placing an order does not depend on the catalog service being up.
 *
 * @param orderable {@code false} once the product was discontinued.
 */
public record ProductReplica(UUID productId, String name, Money price, boolean orderable) {

	public ProductReplica withPrice(Money newPrice) {
		return new ProductReplica(productId, name, newPrice, orderable);
	}

	public ProductReplica discontinued() {
		return new ProductReplica(productId, name, price, false);
	}
}
