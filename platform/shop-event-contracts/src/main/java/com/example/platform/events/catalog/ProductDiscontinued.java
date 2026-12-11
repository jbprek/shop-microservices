package com.example.platform.events.catalog;

import java.time.Instant;
import java.util.UUID;

import org.jmolecules.event.annotation.DomainEvent;

import com.example.platform.events.IntegrationEvent;

/**
 * A product can no longer be ordered.
 */
@DomainEvent
public record ProductDiscontinued(UUID eventId, Instant occurredAt, UUID productId) implements IntegrationEvent {

	public static ProductDiscontinued of(UUID productId, Instant now) {
		return new ProductDiscontinued(UUID.randomUUID(), now, productId);
	}

	@Override
	public String partitionKey() {
		return productId.toString();
	}
}
