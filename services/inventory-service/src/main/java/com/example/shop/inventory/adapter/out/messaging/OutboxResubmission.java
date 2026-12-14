package com.example.shop.inventory.adapter.out.messaging;

import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.modulith.events.IncompleteEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Retries the outbox: event publications whose externalization to Kafka failed (e.g. the broker was unreachable) are
 * resubmitted periodically instead of only on the next restart. Publications stuck in progress are marked failed by
 * Spring Modulith's staleness check ({@code spring.modulith.events.staleness.*}) and are then picked up here as well.
 * Consumers deduplicate with their inbox, so a resubmitted event that had in fact arrived is harmless.
 */
@Component
class OutboxResubmission {

	private static final Logger log = LoggerFactory.getLogger(OutboxResubmission.class);

	private final IncompleteEventPublications publications;
	private final Duration minAge;

	OutboxResubmission(IncompleteEventPublications publications,
			@Value("${shop.outbox.resubmit-min-age:1m}") Duration minAge) {
		this.publications = publications;
		this.minAge = minAge;
	}

	@Scheduled(initialDelayString = "${shop.outbox.resubmit-interval:1m}",
			fixedDelayString = "${shop.outbox.resubmit-interval:1m}")
	void resubmitFailedPublications() {

		try {
			publications.resubmitIncompletePublications(ResubmissionOptions.defaults().withMinAge(minAge));
		}
		catch (RuntimeException ex) {
			// e.g. the database is unavailable: the next run tries again
			log.warn("Resubmitting failed event publications failed", ex);
		}
	}
}
