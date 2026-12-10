package com.example.shop.orders.domain;

import java.util.Objects;
import java.util.UUID;

import org.jmolecules.ddd.types.Identifier;

public record OrderLineId(UUID value) implements Identifier {

	public OrderLineId {
		Objects.requireNonNull(value, "Order line id must not be null");
	}

	public static OrderLineId newId() {
		return new OrderLineId(UUID.randomUUID());
	}
}
