package com.example.platform.events.inventory;

import java.time.Instant;
import java.util.UUID;

import org.jmolecules.event.annotation.DomainEvent;

import com.example.platform.events.IntegrationEvent;

/**
 * Stock for every line of the order was reserved.
 */
@DomainEvent
public record StockReserved(UUID eventId, Instant occurredAt, UUID orderId) implements IntegrationEvent {

	public static StockReserved of(UUID orderId, Instant now) {
		return new StockReserved(UUID.randomUUID(), now, orderId);
	}

	@Override
	public String partitionKey() {
		return orderId.toString();
	}
}
