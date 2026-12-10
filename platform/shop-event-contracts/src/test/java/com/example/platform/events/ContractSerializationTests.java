package com.example.platform.events;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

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

import tools.jackson.databind.json.JsonMapper;

/**
 * Contract test: every integration event survives a JSON round-trip, and the partition key is not serialized.
 */
class ContractSerializationTests {

	static final JsonMapper mapper = JsonMapper.builder().build();
	static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");
	static final UUID ID = UUID.randomUUID();

	static Stream<IntegrationEvent> events() {

		var items = List.of(new OrderedItem(UUID.randomUUID(), 2));

		return Stream.of(
				ProductRegistered.of(ID, "MUG-001", "Mug", new BigDecimal("4.50"), "EUR", NOW),
				ProductPriceChanged.of(ID, new BigDecimal("5.00"), "EUR", NOW),
				ProductDiscontinued.of(ID, NOW),
				OrderPlaced.of(ID, "alice", items, new BigDecimal("9.00"), "EUR", NOW),
				OrderConfirmed.of(ID, NOW),
				OrderRejected.of(ID, "no stock", NOW),
				OrderCancelled.of(ID, items, "changed mind", NOW),
				OrderCompleted.of(ID, NOW),
				StockReserved.of(ID, NOW),
				StockReservationFailed.of(ID, List.of(new StockReservationFailed.Shortage(ID, 5, 1)), NOW));
	}

	@ParameterizedTest
	@MethodSource("events")
	void roundTripsThroughJson(IntegrationEvent event) {

		var json = mapper.writeValueAsString(event);
		var read = mapper.readValue(json, event.getClass());

		assertThat(read).isEqualTo(event);
		assertThat(json).doesNotContain("partitionKey");
	}
}
