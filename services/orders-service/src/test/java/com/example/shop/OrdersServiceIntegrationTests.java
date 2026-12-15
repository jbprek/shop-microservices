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
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.example.platform.events.IntegrationEvent;
import com.example.platform.events.Topics;
import com.example.platform.events.catalog.ProductDiscontinued;
import com.example.platform.events.catalog.ProductPriceChanged;
import com.example.platform.events.catalog.ProductRegistered;
import com.example.platform.events.inventory.StockReservationFailed;
import com.example.platform.events.inventory.StockReservationFailed.Shortage;
import com.example.platform.events.inventory.StockReserved;
import com.example.platform.events.orders.OrderConfirmed;
import com.example.platform.events.orders.OrderPlaced;
import com.example.platform.events.orders.OrderRejected;
import com.example.shop.orders.port.out.ProductReplicas;
import com.jayway.jsonpath.JsonPath;

/**
 * The orders service in isolation, with the other services simulated by publishing their events to the embedded
 * broker: catalog events feed the product replica, inventory replies drive the saga.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
// Topics and dead-letter topics are created by kafka-init.sh in Docker; here by the embedded broker
@EmbeddedKafka(partitions = 1,
		topics = { Topics.CATALOG_PRODUCTS, Topics.ORDERS, Topics.INVENTORY_RESERVATIONS,
				Topics.CATALOG_PRODUCTS + ".orders-service-dlt", Topics.INVENTORY_RESERVATIONS + ".orders-service-dlt" })
class OrdersServiceIntegrationTests {

	static final Duration TIMEOUT = Duration.ofSeconds(20);

	@Autowired MockMvcTester mvc;
	@Autowired KafkaTemplate<Object, Object> kafka;
	@Autowired EmbeddedKafkaBroker broker;
	@Value("${spring.kafka.properties.schema.registry.url}") String schemaRegistry;
	@Autowired ProductReplicas replicas;

	@Test
	void orderIsConfirmedWhenInventoryReservesStock() throws Exception {

		var productId = givenCatalogProduct("4.50");

		try (var probe = new TopicProbe(broker, schemaRegistry, Topics.ORDERS)) {

			var orderId = placeOrder(productId, 2);

			var placed = probe.awaitEvent(OrderPlaced.class, orderId);
			assertThat(placed.key()).isEqualTo(orderId);

			publish(Topics.INVENTORY_RESERVATIONS, StockReserved.of(UUID.fromString(orderId), Instant.now()));

			awaitStatus(orderId, "CONFIRMED");
			probe.awaitEvent(OrderConfirmed.class, orderId);
		}
	}

	@Test
	void orderIsRejectedWhenInventoryLacksStock() throws Exception {

		var productId = givenCatalogProduct("4.50");

		try (var probe = new TopicProbe(broker, schemaRegistry, Topics.ORDERS)) {

			var orderId = placeOrder(productId, 5);

			publish(Topics.INVENTORY_RESERVATIONS, StockReservationFailed.of(UUID.fromString(orderId),
					List.of(new Shortage(productId, 5, 1)), Instant.now()));

			awaitStatus(orderId, "REJECTED");
			assertThat(mvc.get().with(Tokens.customer("alice")).uri("/api/orders/{id}", orderId)).bodyJson()
					.extractingPath("$.closingReason").asString().contains("Insufficient stock");
			probe.awaitEvent(OrderRejected.class, orderId);
		}
	}

	/**
	 * A reply for an order that does not exist cannot succeed on retry: it goes to the dead-letter topic at once
	 * instead of after the exponential backoff (1 + 2 + 4 + 8 s).
	 */
	@Test
	void permanentFailuresAreDeadLetteredWithoutRetries() {

		var orderId = UUID.randomUUID();

		try (var deadLetters = new TopicProbe(broker, schemaRegistry, Topics.INVENTORY_RESERVATIONS + ".orders-service-dlt")) {

			var sent = System.nanoTime();
			publish(Topics.INVENTORY_RESERVATIONS, StockReserved.of(orderId, Instant.now()));

			deadLetters.awaitEvent(StockReserved.class, orderId);

			assertThat(Duration.ofNanos(System.nanoTime() - sent)).isLessThan(Duration.ofSeconds(10));
		}
	}

	@Test
	void redeliveredEventsAreProcessedOnlyOnce() {

		var productId = UUID.randomUUID();
		var registered = ProductRegistered.of(productId, "TEA-1", "Tea", new BigDecimal("7.00"), "EUR", Instant.now());

		publish(Topics.CATALOG_PRODUCTS, registered);
		publish(Topics.CATALOG_PRODUCTS, ProductPriceChanged.of(productId, new BigDecimal("8.00"), "EUR", Instant.now()));

		awaitReplicaPrice(productId, "8.00");

		// Redelivery of the old event (same eventId) must not reset the price to 7.00
		publish(Topics.CATALOG_PRODUCTS, registered);
		publish(Topics.CATALOG_PRODUCTS, ProductDiscontinued.of(productId, Instant.now()));

		await().atMost(TIMEOUT).until(() -> !replicas.findById(productId).orElseThrow().orderable());
		assertThat(replicas.findById(productId).orElseThrow().price().amount()).isEqualByComparingTo("8.00");
	}

	@Test
	void discontinuedOrUnknownProductsCannotBeOrdered() {

		var productId = givenCatalogProduct("4.50");
		publish(Topics.CATALOG_PRODUCTS, ProductDiscontinued.of(productId, Instant.now()));
		await().atMost(TIMEOUT).until(() -> !replicas.findById(productId).orElseThrow().orderable());

		assertThat(orderRequest(productId, 1)).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
		assertThat(orderRequest(UUID.randomUUID(), 1)).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
	}

	// --- helpers ---

	private UUID givenCatalogProduct(String price) {

		var productId = UUID.randomUUID();

		publish(Topics.CATALOG_PRODUCTS,
				ProductRegistered.of(productId, "MUG-1", "Coffee mug", new BigDecimal(price), "EUR", Instant.now()));
		awaitReplicaPrice(productId, price);

		return productId;
	}

	private void publish(String topic, IntegrationEvent event) {
		kafka.send(topic, event.partitionKey(), event).join();
	}

	private void awaitReplicaPrice(UUID productId, String price) {
		await().atMost(TIMEOUT).until(() -> replicas.findById(productId)
				.map(it -> it.price().amount().compareTo(new BigDecimal(price)) == 0).orElse(false));
	}

	private String placeOrder(UUID productId, int quantity) throws Exception {

		var result = orderRequest(productId, quantity).exchange();

		assertThat(result).hasStatus(HttpStatus.CREATED);
		assertThat(result).bodyJson().extractingPath("$.status").isEqualTo("PLACED");

		return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
	}

	private MockMvcTester.MockMvcRequestBuilder orderRequest(UUID productId, int quantity) {

		return mvc.post().with(Tokens.customer("alice")).uri("/api/orders")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{ "items": [ { "productId": "%s", "quantity": %d } ] }
						""".formatted(productId, quantity));
	}

	private void awaitStatus(String orderId, String status) {
		await().atMost(TIMEOUT).untilAsserted(() -> assertThat(mvc.get().with(Tokens.customer("alice")).uri("/api/orders/{id}", orderId))
				.bodyJson().extractingPath("$.status").isEqualTo(status));
	}
}
