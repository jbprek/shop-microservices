package com.example.platform.events.catalog;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.jmolecules.event.annotation.DomainEvent;

import com.example.platform.events.IntegrationEvent;

/**
 * A product was added to the catalog. Carries the full product state (event-carried state transfer) so consumers
 * can build local replicas without calling the catalog.
 */
@DomainEvent
public record ProductRegistered(UUID eventId, Instant occurredAt, UUID productId, String sku, String name,
		BigDecimal price, String currency) implements IntegrationEvent {

	public static ProductRegistered of(UUID productId, String sku, String name, BigDecimal price, String currency,
			Instant now) {
		return new ProductRegistered(UUID.randomUUID(), now, productId, sku, name, price, currency);
	}

	@Override
	public String partitionKey() {
		return productId.toString();
	}
}
