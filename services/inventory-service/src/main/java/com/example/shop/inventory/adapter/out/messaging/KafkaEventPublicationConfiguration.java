package com.example.shop.inventory.adapter.out.messaging;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.modulith.events.EventExternalizationConfiguration;
import org.springframework.modulith.events.RoutingTarget;

import com.example.platform.events.IntegrationEvent;
import com.example.platform.events.Topics;

/**
 * Externalizes every {@link IntegrationEvent} published inside this service to the topic the service owns.
 * <p>
 * The events live in the shared contracts library (outside this application's package), so they are selected
 * explicitly by type rather than by {@code @Externalized}. The message key is the aggregate id, preserving per-order
 * ordering.
 * <p>
 * The topic is created by {@code docker/kafka/kafka-init.sh}, and the event is written as Avro by
 * {@code IntegrationEventAvroSerializer} (application.yml, ADR-0017).
 */
@Configuration(proxyBeanMethods = false)
class KafkaEventPublicationConfiguration {

	@Bean
	EventExternalizationConfiguration eventExternalizationConfiguration() {

		return EventExternalizationConfiguration.externalizing()
				.selectByType(IntegrationEvent.class)
				.routeAll(event -> RoutingTarget.forTarget(Topics.INVENTORY_RESERVATIONS)
						.andKey(((IntegrationEvent) event).partitionKey()))
				.build();
	}
}
