package com.example.platform.avro;

import java.util.Map;

import org.apache.kafka.common.serialization.Deserializer;

import io.confluent.kafka.serializers.KafkaAvroDeserializer;

/**
 * Kafka value deserializer: reads Avro with Confluent's deserializer (as the generated classes, using the writer's
 * schema from Schema Registry) and returns the matching shop-event-contracts record. Listeners dispatch on that
 * record type with {@code @KafkaHandler}.
 */
public class IntegrationEventAvroDeserializer implements Deserializer<Object> {

	private final KafkaAvroDeserializer delegate;

	public IntegrationEventAvroDeserializer() {
		this(new KafkaAvroDeserializer());
	}

	IntegrationEventAvroDeserializer(KafkaAvroDeserializer delegate) {
		this.delegate = delegate;
	}

	@Override
	public void configure(Map<String, ?> configs, boolean isKey) {
		delegate.configure(AvroSerdeConfig.withDefaults(configs), isKey);
	}

	@Override
	public Object deserialize(String topic, byte[] data) {

		var avro = delegate.deserialize(topic, data);

		return avro == null ? null : AvroEventMapper.fromAvro(avro);
	}

	@Override
	public void close() {
		delegate.close();
	}
}
