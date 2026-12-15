package com.example.platform.avro;

import java.util.HashMap;
import java.util.Map;

import io.confluent.kafka.serializers.AbstractKafkaSchemaSerDeConfig;
import io.confluent.kafka.serializers.KafkaAvroDeserializerConfig;
import io.confluent.kafka.serializers.subject.RecordNameStrategy;

/**
 * Settings both directions need, so that the services only configure the registry URL and whether to auto-register.
 */
final class AvroSerdeConfig {

	private AvroSerdeConfig() {}

	static Map<String, Object> withDefaults(Map<String, ?> configs) {

		var result = new HashMap<String, Object>(configs);

		// One subject per event type (= full record name): a topic carries several event types (ADR-0017)
		result.putIfAbsent(AbstractKafkaSchemaSerDeConfig.VALUE_SUBJECT_NAME_STRATEGY, RecordNameStrategy.class);
		// Read into the generated classes, with UUID, Instant and BigDecimal for the logical types
		result.putIfAbsent(KafkaAvroDeserializerConfig.SPECIFIC_AVRO_READER_CONFIG, true);
		result.putIfAbsent(KafkaAvroDeserializerConfig.AVRO_USE_LOGICAL_TYPE_CONVERTERS_CONFIG, true);

		return result;
	}
}
