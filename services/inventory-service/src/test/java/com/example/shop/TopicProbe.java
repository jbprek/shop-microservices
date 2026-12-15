package com.example.shop;

import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.springframework.kafka.test.EmbeddedKafkaBroker;

import com.example.platform.avro.IntegrationEventAvroDeserializer;

/**
 * Test helper: reads a topic the way another service does – Avro, decoded with the writer's schema from the
 * (in-memory) Schema Registry into the contract records – and waits for an event of a given type that mentions a
 * given value (e.g. an aggregate id) in its {@code toString()}.
 */
final class TopicProbe implements AutoCloseable {

	private final KafkaConsumer<String, Object> consumer;
	private final List<ConsumerRecord<String, Object>> received = new ArrayList<>();

	/**
	 * @param schemaRegistry the URL the service uses ({@code spring.kafka.properties.schema.registry.url})
	 */
	TopicProbe(EmbeddedKafkaBroker broker, String schemaRegistry, String topic) {

		consumer = new KafkaConsumer<>(Map.of(
				ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, broker.getBrokersAsString(),
				ConsumerConfig.GROUP_ID_CONFIG, "probe-" + UUID.randomUUID(),
				ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
				ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
				ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, IntegrationEventAvroDeserializer.class,
				"schema.registry.url", schemaRegistry));

		consumer.subscribe(List.of(topic));
	}

	ConsumerRecord<String, Object> awaitEvent(Class<?> eventType, Object mentioning) {

		await().atMost(Duration.ofSeconds(20)).until(() -> {
			consumer.poll(Duration.ofMillis(250)).forEach(received::add);
			return find(eventType, mentioning).isPresent();
		});

		return find(eventType, mentioning).orElseThrow();
	}

	private Optional<ConsumerRecord<String, Object>> find(Class<?> eventType, Object mentioning) {

		return received.stream()
				.filter(it -> eventType.isInstance(it.value()))
				.filter(it -> it.value().toString().contains(mentioning.toString()))
				.findFirst();
	}

	@Override
	public void close() {
		consumer.close();
	}
}
