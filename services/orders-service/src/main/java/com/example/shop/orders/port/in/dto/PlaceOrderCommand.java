package com.example.shop.orders.port.in.dto;

import java.util.List;
import java.util.UUID;

/**
 * @param customerId the customer's stable id (the token's subject)
 * @param customerName how the customer is shown to staff (the username); may be {@code null}
 */
public record PlaceOrderCommand(String customerId, String customerName, List<Item> items) {

	public PlaceOrderCommand {
		items = items == null ? List.of() : List.copyOf(items);
	}

	public record Item(UUID productId, int quantity) {}
}
