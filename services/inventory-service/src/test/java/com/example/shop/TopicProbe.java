package com.example.shop;

import static org.awaitility.Awaitility.await;

import java.nio.charset.StandardCharsets;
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

/**
 * Test helper: reads a topic as raw JSON strings – exactly what another service would see on the wire – and waits
 * for a message of a given event type that mentions a given value (e.g. an aggregate id).
 */
final class TopicProbe implements AutoCloseable {

	/** Header with the payload's fully qualified class name, written by Spring Kafka's JSON serializer. */
	static final String TYPE_HEADER = "__TypeId__";

	private final KafkaConsumer<String, String> consumer;
	private final List<ConsumerRecord<String, String>> received = new ArrayList<>();

	TopicProbe(EmbeddedKafkaBroker broker, String topic) {

		consumer = new KafkaConsumer<>(Map.of(
				ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, broker.getBrokersAsString(),
				ConsumerConfig.GROUP_ID_CONFIG, "probe-" + UUID.randomUUID(),
				ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
				ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
				ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class));

		consumer.subscribe(List.of(topic));
	}

	ConsumerRecord<String, String> awaitEvent(Class<?> eventType, Object mentioning) {

		await().atMost(Duration.ofSeconds(20)).until(() -> {
			consumer.poll(Duration.ofMillis(250)).forEach(received::add);
			return find(eventType, mentioning).isPresent();
		});

		return find(eventType, mentioning).orElseThrow();
	}

	private Optional<ConsumerRecord<String, String>> find(Class<?> eventType, Object mentioning) {

		return received.stream()
				.filter(it -> eventType.getName().equals(typeOf(it)))
				.filter(it -> it.value().contains(mentioning.toString()))
				.findFirst();
	}

	static String typeOf(ConsumerRecord<String, String> record) {

		var header = record.headers().lastHeader(TYPE_HEADER);

		return header == null ? null : new String(header.value(), StandardCharsets.UTF_8);
	}

	@Override
	public void close() {
		consumer.close();
	}
}
