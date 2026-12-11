package com.example.platform.events.orders;

import java.time.Instant;
import java.util.UUID;

import org.jmolecules.event.annotation.DomainEvent;

import com.example.platform.events.IntegrationEvent;

/**
 * A confirmed order was fulfilled.
 */
@DomainEvent
public record OrderCompleted(UUID eventId, Instant occurredAt, UUID orderId) implements IntegrationEvent {

	public static OrderCompleted of(UUID orderId, Instant now) {
		return new OrderCompleted(UUID.randomUUID(), now, orderId);
	}

	@Override
	public String partitionKey() {
		return orderId.toString();
	}
}
