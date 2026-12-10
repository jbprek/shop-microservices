package com.example.shop.orders.adapter.in.messaging;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

import com.example.platform.events.Topics;

/**
 * Consumer error handling: a failing record is retried 3 times, 1 s apart, then published to this service's own
 * dead-letter topic {@code <topic>.<service>-dlt} (same partition), so one poison message cannot block its partition
 * and two services consuming the same topic never mix their dead letters.
 * Deserialization failures go straight to the dead-letter topic (see ErrorHandlingDeserializer in application.yml).
 * <p>
 * Spring Boot applies the single {@link DefaultErrorHandler} bean to all {@code @KafkaListener} containers.
 */
@Configuration(proxyBeanMethods = false)
class KafkaConsumerConfiguration {

	static final String SERVICE = "orders-service";

	static String deadLetterTopic(String topic) {
		return topic + "." + SERVICE + "-dlt";
	}

	@Bean
	DefaultErrorHandler kafkaErrorHandler(KafkaOperations<?, ?> kafka) {

		var recoverer = new DeadLetterPublishingRecoverer(kafka,
				(record, exception) -> new TopicPartition(deadLetterTopic(record.topic()), record.partition()));

		return new DefaultErrorHandler(recoverer, new FixedBackOff(1_000L, 3));
	}

	// Dead-letter topics for the topics this service consumes. Owned by this service, because only it writes them.

	@Bean
	NewTopic catalogProductsDeadLetterTopic(@Value("${shop.kafka.partitions:3}") int partitions,
			@Value("${shop.kafka.replicas:1}") int replicas) {
		return TopicBuilder.name(deadLetterTopic(Topics.CATALOG_PRODUCTS)).partitions(partitions).replicas(replicas)
				.build();
	}

	@Bean
	NewTopic inventoryReservationsDeadLetterTopic(@Value("${shop.kafka.partitions:3}") int partitions,
			@Value("${shop.kafka.replicas:1}") int replicas) {
		return TopicBuilder.name(deadLetterTopic(Topics.INVENTORY_RESERVATIONS)).partitions(partitions).replicas(replicas).build();
	}
}
