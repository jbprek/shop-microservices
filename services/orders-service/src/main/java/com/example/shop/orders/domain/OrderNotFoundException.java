package com.example.shop.orders.domain;

import com.example.platform.kernel.ResourceNotFoundException;

public class OrderNotFoundException extends ResourceNotFoundException {

	public OrderNotFoundException(OrderId id) {
		super("Order %s not found".formatted(id));
	}
}
