package com.example.shop.inventory.adapter.in.messaging;

import java.time.Clock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.example.platform.events.IntegrationEvent;
import com.example.shop.inventory.adapter.in.messaging.entity.ProcessedEvent;

/**
 * Idempotent consumer (inbox pattern). Kafka delivers at least once – e.g. after a rebalance, or when the database
 * commit succeeded but the offset commit did not. Each handler asks {@link #firstDelivery} inside its transaction and
 * skips events already processed.
 * <p>
 * Requires an active transaction ({@link Propagation#MANDATORY}) so the inbox entry commits or rolls back together
 * with the business change.
 */
@Component
class IdempotentConsumer {

	private static final Logger log = LoggerFactory.getLogger(IdempotentConsumer.class);

	private final ProcessedEventRepository processed;
	private final Clock clock;

	IdempotentConsumer(ProcessedEventRepository processed, Clock clock) {
		this.processed = processed;
		this.clock = clock;
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public boolean firstDelivery(IntegrationEvent event) {

		if (processed.existsById(event.eventId())) {
			log.info("Skipping duplicate {} {}", event.getClass().getSimpleName(), event.eventId());
			return false;
		}

		processed.save(new ProcessedEvent(event.eventId(), event.getClass().getSimpleName(), clock.instant()));

		return true;
	}
}
