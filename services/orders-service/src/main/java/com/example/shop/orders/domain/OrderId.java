package com.example.shop.orders.domain;

import java.util.Objects;
import java.util.UUID;

import org.jmolecules.ddd.types.Identifier;

public record OrderId(UUID value) implements Identifier {

	public OrderId {
		Objects.requireNonNull(value, "Order id must not be null");
	}

	public static OrderId newId() {
		return new OrderId(UUID.randomUUID());
	}

	@Override
	public String toString() {
		return value.toString();
	}
}
