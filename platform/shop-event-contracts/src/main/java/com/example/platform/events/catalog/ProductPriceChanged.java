package com.example.platform.events.catalog;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.jmolecules.event.annotation.DomainEvent;

import com.example.platform.events.IntegrationEvent;

/**
 * The list price of a product changed. Orders already placed keep their captured price.
 */
@DomainEvent
public record ProductPriceChanged(UUID eventId, Instant occurredAt, UUID productId, BigDecimal price, String currency)
		implements IntegrationEvent {

	public static ProductPriceChanged of(UUID productId, BigDecimal price, String currency, Instant now) {
		return new ProductPriceChanged(UUID.randomUUID(), now, productId, price, currency);
	}

	@Override
	public String partitionKey() {
		return productId.toString();
	}
}
