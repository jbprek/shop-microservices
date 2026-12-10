package com.example.shop.inventory.domain;

import com.example.platform.kernel.ResourceNotFoundException;

public class StockItemNotFoundException extends ResourceNotFoundException {

	public StockItemNotFoundException(StockItemId id) {
		super("No stock tracked for product %s".formatted(id));
	}
}
