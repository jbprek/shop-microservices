package com.example.shop.inventory.adapter.in.messaging;

import org.apache.kafka.common.TopicPartition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;

import com.example.platform.kernel.DomainException;
import com.example.platform.kernel.ResourceNotFoundException;

/**
 * Consumer error handling: a failing record is retried up to 4 times with exponential backoff (1 s, 2 s, 4 s, 8 s),
 * then published to this service's own dead-letter topic {@code <topic>.<service>-dlt} (same partition), so one
 * poison message cannot block its partition and two services consuming the same topic never mix their dead letters.
 * <p>
 * Each retry runs the listener again in a new transaction, which also resolves optimistic-locking conflicts with a
 * concurrent HTTP request. Failures that a retry cannot fix (a broken business rule, invalid data, an unknown
 * aggregate) go to the dead-letter topic at once, and so do deserialization failures (see ErrorHandlingDeserializer
 * in application.yml). See docs/adr/0016.
 * <p>
 * Spring Boot applies the single {@link DefaultErrorHandler} bean to all {@code @KafkaListener} containers.
 * <p>
 * The dead-letter topics are created, like all topics, by {@code docker/kafka/kafka-init.sh} at startup (ADR-0017);
 * a topic consumed here needs its {@link #deadLetterTopic(String)} added there.
 */
@Configuration(proxyBeanMethods = false)
class KafkaConsumerConfiguration {

	static final String SERVICE = "inventory-service";

	static String deadLetterTopic(String topic) {
		return topic + "." + SERVICE + "-dlt";
	}

	@Bean
	DefaultErrorHandler kafkaErrorHandler(KafkaOperations<?, ?> kafka) {

		var recoverer = new DeadLetterPublishingRecoverer(kafka,
				(record, exception) -> new TopicPartition(deadLetterTopic(record.topic()), record.partition()));

		var backOff = new ExponentialBackOffWithMaxRetries(4);
		backOff.setInitialInterval(1_000L);
		backOff.setMultiplier(2.0);
		backOff.setMaxInterval(10_000L);

		var handler = new DefaultErrorHandler(recoverer, backOff);
		handler.addNotRetryableExceptions(DomainException.class, ResourceNotFoundException.class,
				IllegalArgumentException.class);

		return handler;
	}
}
