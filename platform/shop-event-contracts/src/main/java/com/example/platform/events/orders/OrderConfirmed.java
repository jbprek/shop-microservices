package com.example.platform.events.orders;

import java.time.Instant;
import java.util.UUID;

import org.jmolecules.event.annotation.DomainEvent;

import com.example.platform.events.IntegrationEvent;

/**
 * Stock for all lines was reserved; the order is binding.
 */
@DomainEvent
public record OrderConfirmed(UUID eventId, Instant occurredAt, UUID orderId) implements IntegrationEvent {

	public static OrderConfirmed of(UUID orderId, Instant now) {
		return new OrderConfirmed(UUID.randomUUID(), now, orderId);
	}

	@Override
	public String partitionKey() {
		return orderId.toString();
	}
}
