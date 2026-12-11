package com.example.platform.events.orders;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.jmolecules.event.annotation.DomainEvent;

import com.example.platform.events.IntegrationEvent;

/**
 * A customer placed an order. Starts the reservation saga: inventory answers with {@code StockReserved} or
 * {@code StockReservationFailed}.
 */
@DomainEvent
public record OrderPlaced(UUID eventId, Instant occurredAt, UUID orderId, String customerId, List<OrderedItem> items,
		BigDecimal total, String currency) implements IntegrationEvent {

	public OrderPlaced {
		items = List.copyOf(items);
	}

	public static OrderPlaced of(UUID orderId, String customerId, List<OrderedItem> items, BigDecimal total,
			String currency, Instant now) {
		return new OrderPlaced(UUID.randomUUID(), now, orderId, customerId, items, total, currency);
	}

	@Override
	public String partitionKey() {
		return orderId.toString();
	}
}
