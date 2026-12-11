package com.example.platform.events.orders;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.jmolecules.event.annotation.DomainEvent;

import com.example.platform.events.IntegrationEvent;

/**
 * A placed or confirmed order was cancelled. Inventory releases any reservation for it.
 */
@DomainEvent
public record OrderCancelled(UUID eventId, Instant occurredAt, UUID orderId, List<OrderedItem> items, String reason)
		implements IntegrationEvent {

	public OrderCancelled {
		items = List.copyOf(items);
	}

	public static OrderCancelled of(UUID orderId, List<OrderedItem> items, String reason, Instant now) {
		return new OrderCancelled(UUID.randomUUID(), now, orderId, items, reason);
	}

	@Override
	public String partitionKey() {
		return orderId.toString();
	}
}
