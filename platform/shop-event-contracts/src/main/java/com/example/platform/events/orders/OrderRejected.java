package com.example.platform.events.orders;

import java.time.Instant;
import java.util.UUID;

import org.jmolecules.event.annotation.DomainEvent;

import com.example.platform.events.IntegrationEvent;

/**
 * The order could not be fulfilled (e.g. insufficient stock). Nothing was reserved.
 */
@DomainEvent
public record OrderRejected(UUID eventId, Instant occurredAt, UUID orderId, String reason) implements IntegrationEvent {

	public static OrderRejected of(UUID orderId, String reason, Instant now) {
		return new OrderRejected(UUID.randomUUID(), now, orderId, reason);
	}

	@Override
	public String partitionKey() {
		return orderId.toString();
	}
}
