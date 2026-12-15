package com.example.platform.avro;

import java.util.Map;

import org.apache.kafka.common.serialization.Serializer;

import com.example.platform.events.IntegrationEvent;

import io.confluent.kafka.serializers.KafkaAvroSerializer;

/**
 * Kafka value serializer: writes an {@link IntegrationEvent} record as Avro, using Confluent's serializer and the
 * schemas registered in Schema Registry.
 * <p>
 * A {@code byte[]} value is written unchanged: the dead-letter publisher forwards records that could not be
 * deserialized as their raw bytes.
 */
public class IntegrationEventAvroSerializer implements Serializer<Object> {

	private final KafkaAvroSerializer delegate;

	public IntegrationEventAvroSerializer() {
		this(new KafkaAvroSerializer());
	}

	IntegrationEventAvroSerializer(KafkaAvroSerializer delegate) {
		this.delegate = delegate;
	}

	@Override
	public void configure(Map<String, ?> configs, boolean isKey) {
		delegate.configure(AvroSerdeConfig.withDefaults(configs), isKey);
	}

	@Override
	public byte[] serialize(String topic, Object data) {

		return switch (data) {
			case null -> null;
			case byte[] raw -> raw;
			case IntegrationEvent event -> delegate.serialize(topic, AvroEventMapper.toAvro(event));
			default -> throw new IllegalArgumentException(
					"Only integration events can be sent, not " + data.getClass().getName());
		};
	}

	@Override
	public void close() {
		delegate.close();
	}
}
