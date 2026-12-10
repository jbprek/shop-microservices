package com.example.platform.events;

import java.time.Instant;
import java.util.UUID;

import org.jmolecules.event.types.DomainEvent;

/**
 * An event that crosses a service boundary.
 * <p>
 * Rules for all implementations:
 * <ul>
 * <li>Immutable records with only JSON-friendly component types (UUID, String, BigDecimal, Instant, int, lists of
 * nested records). No domain types – the receiving service has its own model.</li>
 * <li>{@link #eventId()} is unique per event and used by consumers for de-duplication (idempotent consumer).</li>
 * <li>{@link #partitionKey()} becomes the Kafka message key: all events of one aggregate land on the same partition and
 * are consumed in publication order.</li>
 * <li>Evolve additively only: new optional fields are fine; renames/removals require a new type or topic version.</li>
 * </ul>
 */
public interface IntegrationEvent extends DomainEvent {

	UUID eventId();

	Instant occurredAt();

	/**
	 * Not a record component, so it is not serialized.
	 */
	String partitionKey();
}
