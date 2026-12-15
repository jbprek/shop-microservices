package com.example.shop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.example.platform.events.IntegrationEvent;
import com.example.platform.events.Topics;
import com.example.platform.events.catalog.ProductRegistered;
import com.example.platform.events.inventory.StockReservationFailed;
import com.example.platform.events.inventory.StockReserved;
import com.example.platform.events.orders.OrderCancelled;
import com.example.platform.events.orders.OrderPlaced;
import com.example.platform.events.orders.OrderedItem;

/**
 * The inventory service in isolation: catalog and orders are simulated by publishing their events; the saga reply is
 * read from the inventory's own topic.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
// Topics and dead-letter topics are created by kafka-init.sh in Docker; here by the embedded broker
@EmbeddedKafka(partitions = 1,
		topics = { Topics.CATALOG_PRODUCTS, Topics.ORDERS, Topics.INVENTORY_RESERVATIONS,
				Topics.CATALOG_PRODUCTS + ".inventory-service-dlt", Topics.ORDERS + ".inventory-service-dlt" })
class InventoryServiceIntegrationTests {

	static final Duration TIMEOUT = Duration.ofSeconds(20);

	@Autowired MockMvcTester mvc;
	@Autowired KafkaTemplate<Object, Object> kafka;
	@Autowired EmbeddedKafkaBroker broker;
	@Value("${spring.kafka.properties.schema.registry.url}") String schemaRegistry;

	@Test
	void reservesStockForPlacedOrdersAndReleasesOnCancellation() {

		var productId = givenProductWithStock(10);
		var orderId = UUID.randomUUID();
		var items = List.of(new OrderedItem(productId, 3));

		try (var probe = new TopicProbe(broker, schemaRegistry, Topics.INVENTORY_RESERVATIONS)) {

			publish(Topics.ORDERS, OrderPlaced.of(orderId, "alice", items, new BigDecimal("13.50"), "EUR", Instant.now()));

			var reply = probe.awaitEvent(StockReserved.class, orderId);
			assertThat(reply.key()).isEqualTo(orderId.toString());
			awaitReserved(productId, 3);

			publish(Topics.ORDERS, OrderCancelled.of(orderId, items, "Changed my mind", Instant.now()));
			awaitReserved(productId, 0);
		}
	}

	@Test
	void repliesFailureAndReservesNothingIfAnyLineIsShort() {

		var plenty = givenProductWithStock(10);
		var scarce = givenProductWithStock(1);
		var orderId = UUID.randomUUID();

		try (var probe = new TopicProbe(broker, schemaRegistry, Topics.INVENTORY_RESERVATIONS)) {

			publish(Topics.ORDERS, OrderPlaced.of(orderId, "bob",
					List.of(new OrderedItem(plenty, 2), new OrderedItem(scarce, 5)), new BigDecimal("40"), "EUR",
					Instant.now()));

			var reply = probe.awaitEvent(StockReservationFailed.class, orderId);
			assertThat(reply.value().toString()).contains(scarce.toString()).doesNotContain(plenty.toString());

			awaitReserved(plenty, 0);
			awaitReserved(scarce, 0);
		}
	}

	@Test
	void redeliveredOrderPlacedIsHandledOnce() {

		var productId = givenProductWithStock(10);
		var event = OrderPlaced.of(UUID.randomUUID(), "carol", List.of(new OrderedItem(productId, 4)),
				new BigDecimal("18"), "EUR", Instant.now());

		publish(Topics.ORDERS, event);
		publish(Topics.ORDERS, event);

		awaitReserved(productId, 4);
	}

	// --- helpers ---

	private UUID givenProductWithStock(int quantity) {

		var productId = UUID.randomUUID();

		publish(Topics.CATALOG_PRODUCTS,
				ProductRegistered.of(productId, "SKU-" + productId.toString().substring(0, 8), "Product", new BigDecimal("1.00"), "EUR", Instant.now()));

		await().atMost(TIMEOUT).untilAsserted(() -> assertThat(mvc.get().with(Tokens.clerk()).uri("/api/inventory/{id}", productId))
				.hasStatusOk());

		assertThat(mvc.post().with(Tokens.clerk()).uri("/api/inventory/{id}/receipts", productId)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{ \"quantity\": %d }".formatted(quantity)))
				.hasStatusOk();

		return productId;
	}

	private void publish(String topic, IntegrationEvent event) {
		kafka.send(topic, event.partitionKey(), event).join();
	}

	private void awaitReserved(UUID productId, int reserved) {
		await().atMost(TIMEOUT).untilAsserted(() -> assertThat(mvc.get().with(Tokens.clerk()).uri("/api/inventory/{id}", productId))
				.bodyJson().extractingPath("$.reserved").isEqualTo(reserved));
	}
}
