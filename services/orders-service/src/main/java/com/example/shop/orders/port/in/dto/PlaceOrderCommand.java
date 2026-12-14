package com.example.shop.orders.port.in.dto;

import java.util.List;
import java.util.UUID;

public record PlaceOrderCommand(String customerId, List<Item> items) {

	public PlaceOrderCommand {
		items = items == null ? List.of() : List.copyOf(items);
	}

	public record Item(UUID productId, int quantity) {}
}
