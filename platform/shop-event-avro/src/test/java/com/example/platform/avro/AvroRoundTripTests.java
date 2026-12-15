package com.example.platform.avro;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericData;
import org.apache.avro.specific.SpecificRecord;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import com.example.platform.events.IntegrationEvent;
import com.example.platform.events.catalog.ProductDiscontinued;
import com.example.platform.events.catalog.ProductPriceChanged;
import com.example.platform.events.catalog.ProductRegistered;
import com.example.platform.events.inventory.StockReservationFailed;
import com.example.platform.events.inventory.StockReserved;
import com.example.platform.events.orders.OrderCancelled;
import com.example.platform.events.orders.OrderCompleted;
import com.example.platform.events.orders.OrderConfirmed;
import com.example.platform.events.orders.OrderPlaced;
import com.example.platform.events.orders.OrderRejected;
import com.example.platform.events.orders.OrderedItem;

import io.confluent.kafka.schemaregistry.testutil.MockSchemaRegistry;

/**
 * Contract test of the wire format: every integration event survives serializer → Schema Registry → deserializer,
 * and the schema files (what kafka-init.sh registers) are exactly the schemas the generated classes write with.
 */
class AvroRoundTripTests {

	static final String REGISTRY = "mock://avro-round-trip";
	static final String TOPIC = "test.topic";
	static final Instant NOW = Instant.parse("2026-12-01T10:00:00.123456Z");
	static final UUID ID = UUID.randomUUID();

	IntegrationEventAvroSerializer serializer = new IntegrationEventAvroSerializer();
	IntegrationEventAvroDeserializer deserializer = new IntegrationEventAvroDeserializer();

	static Stream<IntegrationEvent> events() {

		var items = List.of(new OrderedItem(UUID.randomUUID(), 2));

		return Stream.of(
				ProductRegistered.of(ID, "MUG-001", "Mug", new BigDecimal("4.5000"), "EUR", NOW),
				ProductPriceChanged.of(ID, new BigDecimal("5.0000"), "EUR", NOW),
				ProductDiscontinued.of(ID, NOW),
				OrderPlaced.of(ID, "alice", items, new BigDecimal("9.0000"), "EUR", NOW),
				OrderConfirmed.of(ID, NOW),
				OrderRejected.of(ID, "no stock", NOW),
				OrderRejected.of(ID, null, NOW),
				OrderCancelled.of(ID, items, "changed mind", NOW),
				OrderCancelled.of(ID, items, null, NOW),
				OrderCompleted.of(ID, NOW),
				StockReserved.of(ID, NOW),
				StockReservationFailed.of(ID, List.of(new StockReservationFailed.Shortage(ID, 5, 1)), NOW));
	}

	@BeforeEach
	void configure() {

		var config = Map.of("schema.registry.url", REGISTRY, "auto.register.schemas", true);

		serializer.configure(config, false);
		deserializer.configure(config, false);
	}

	@AfterEach
	void close() {

		serializer.close();
		deserializer.close();
		MockSchemaRegistry.dropScope("avro-round-trip");
	}

	@ParameterizedTest
	@MethodSource("events")
	void roundTripsThroughAvro(IntegrationEvent event) {

		var bytes = serializer.serialize(TOPIC, event);

		assertThat(deserializer.deserialize(TOPIC, bytes)).isEqualTo(event);
	}

	@Test
	void registersOneSubjectPerEventType() throws Exception {

		serializer.serialize(TOPIC, ProductDiscontinued.of(ID, NOW));

		assertThat(MockSchemaRegistry.getClientForScope("avro-round-trip").getAllSubjects())
				.containsExactly("com.example.platform.events.avro.catalog.ProductDiscontinued");
	}

	@Test
	void normalisesAmountsToTheSchemaScaleAndTimestampsToMicros() {

		var event = ProductPriceChanged.of(ID, new BigDecimal("5.2"), "EUR", Instant.parse("2026-12-01T10:00:00.123456789Z"));

		var read = (ProductPriceChanged) deserializer.deserialize(TOPIC, serializer.serialize(TOPIC, event));

		assertThat(read.price()).isEqualTo(new BigDecimal("5.2000"));
		assertThat(read.occurredAt()).isEqualTo(Instant.parse("2026-12-01T10:00:00.123456Z"));
	}

	@Test
	void rejectsAmountsThatNeedRounding() {
		assertThatThrownBy(() -> serializer.serialize(TOPIC,
				ProductPriceChanged.of(ID, new BigDecimal("5.00001"), "EUR", NOW)))
				.isInstanceOf(ArithmeticException.class);
	}

	@Test
	void passesRawBytesAndNullThrough() {

		var raw = new byte[] { 1, 2, 3 };

		assertThat(serializer.serialize(TOPIC, raw)).isSameAs(raw);
		assertThat(serializer.serialize(TOPIC, null)).isNull();
		assertThat(deserializer.deserialize(TOPIC, null)).isNull();
	}

	@Test
	void rejectsValuesThatAreNoIntegrationEvents() {

		assertThatIllegalArgumentException().isThrownBy(() -> serializer.serialize(TOPIC, "text"));
		assertThatIllegalArgumentException().isThrownBy(() -> AvroEventMapper.toAvro(new UnknownEvent()));
	}

	@Test
	void leavesUnknownAvroRecordsUnchanged() {

		var generic = new GenericData.Record(Schema.createRecord("Future", null, "x", false, List.of()));

		assertThat(AvroEventMapper.fromAvro(generic)).isSameAs(generic);
	}

	@ParameterizedTest
	@MethodSource("events")
	void schemaFilesMatchTheGeneratedClasses(IntegrationEvent event) throws IOException {

		var schema = ((SpecificRecord) AvroEventMapper.toAvro(event)).getSchema();
		var context = schema.getNamespace().substring(schema.getNamespace().lastIndexOf('.') + 1);
		var file = Path.of("src/main/avro", context, schema.getName() + ".avsc");

		assertThat(new Schema.Parser().parse(Files.readString(file))).isEqualTo(schema);
	}

	record UnknownEvent() implements IntegrationEvent {

		@Override
		public UUID eventId() {
			return ID;
		}

		@Override
		public Instant occurredAt() {
			return NOW;
		}

		@Override
		public String partitionKey() {
			return "x";
		}
	}
}
