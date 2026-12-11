package com.example.platform.events.inventory;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.jmolecules.event.annotation.DomainEvent;

import com.example.platform.events.IntegrationEvent;

/**
 * Not all lines of the order could be served. Nothing was reserved (all-or-nothing).
 */
@DomainEvent
public record StockReservationFailed(UUID eventId, Instant occurredAt, UUID orderId, List<Shortage> shortages)
		implements IntegrationEvent {

	public StockReservationFailed {
		shortages = List.copyOf(shortages);
	}

	public static StockReservationFailed of(UUID orderId, List<Shortage> shortages, Instant now) {
		return new StockReservationFailed(UUID.randomUUID(), now, orderId, shortages);
	}

	@Override
	public String partitionKey() {
		return orderId.toString();
	}

	public record Shortage(UUID productId, int requested, int available) {}
}
