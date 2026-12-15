package com.example.shop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.example.platform.events.Topics;
import com.example.platform.events.catalog.ProductRegistered;
import com.example.platform.events.orders.OrderPlaced;
import com.example.platform.events.orders.OrderedItem;
import com.jayway.jsonpath.JsonPath;

/**
 * Stock import by SKU: rows for products inventory has not heard of yet are pending until their
 * {@code ProductRegistered} arrives; counts are absolute, so importing twice changes nothing.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@EmbeddedKafka(partitions = 1,
		topics = { Topics.CATALOG_PRODUCTS, Topics.ORDERS, Topics.INVENTORY_RESERVATIONS,
				Topics.CATALOG_PRODUCTS + ".inventory-service-dlt", Topics.ORDERS + ".inventory-service-dlt" })
class InventoryImportIntegrationTests {

	static final Duration TIMEOUT = Duration.ofSeconds(20);

	@Autowired MockMvcTester mvc;
	@Autowired KafkaTemplate<Object, Object> kafka;

	final String run = UUID.randomUUID().toString().substring(0, 8).toUpperCase();

	@Test
	void importsStockOnceProductsAreKnown() throws Exception {

		var sku = "LAMP-" + run;
		var csv = "SKU,onHand\n%s,25\nBAD-%s,-1\nX-%s,lots\n".formatted(sku.toLowerCase(), run, run);

		// Before the catalog's event arrived: pending, not failed
		var early = importStock(csv);
		assertThat(early).containsEntry("rows", 3).containsEntry("pending", 1).containsEntry("failed", 2)
				.containsEntry("applied", 0);
		assertThat(issues(early)).extracting(issue -> issue.get("severity")).containsExactly("PENDING", "ERROR", "ERROR");

		var productId = registerProduct(sku);

		var applied = importStock(csv);
		assertThat(applied).containsEntry("pending", 0).containsEntry("applied", 1);
		assertThat(stock(productId)).containsEntry("sku", sku).containsEntry("onHand", 25).containsEntry("available", 25);

		var again = importStock(csv);
		assertThat(again).containsEntry("applied", 0).containsEntry("unchanged", 1);
	}

	@Test
	void rejectsCountsBelowReservedStock() throws Exception {

		var sku = "DESK-" + run;
		var productId = registerProduct(sku);
		importStock("sku,onHand\n%s,10\n".formatted(sku));

		var order = OrderPlaced.of(UUID.randomUUID(), "dave", List.of(new OrderedItem(productId, 6)),
				new BigDecimal("60"), "EUR", Instant.now());
		kafka.send(Topics.ORDERS, order.partitionKey(), order).join();
		await().atMost(TIMEOUT).untilAsserted(() -> assertThat(stock(productId)).containsEntry("reserved", 6));

		var tooLow = importStock("sku,onHand\n%s,5\n".formatted(sku));
		assertThat(tooLow).containsEntry("failed", 1);
		assertThat((String) issues(tooLow).getFirst().get("message")).contains("below the 6 units reserved");

		assertThat(importStock("sku,onHand\n%s,6\n".formatted(sku))).containsEntry("applied", 1);
		assertThat(stock(productId)).containsEntry("onHand", 6).containsEntry("available", 0);
	}

	@Test
	void rejectsFilesWithoutRequiredColumns() {
		assertThat(mvc.post().with(Tokens.superuser()).uri("/api/imports/stock").contentType("text/csv").content("sku,quantity\nA,1\n"))
				.hasStatus(HttpStatus.BAD_REQUEST).bodyText().contains("Missing CSV column(s): onhand");
	}

	private UUID registerProduct(String sku) {

		var productId = UUID.randomUUID();
		var event = ProductRegistered.of(productId, sku, "Product", new BigDecimal("1.00"), "EUR", Instant.now());

		kafka.send(Topics.CATALOG_PRODUCTS, event.partitionKey(), event).join();
		await().atMost(TIMEOUT).untilAsserted(() -> assertThat(mvc.get().with(Tokens.clerk()).uri("/api/inventory/{id}", productId))
				.hasStatusOk());

		return productId;
	}

	private Map<String, Object> importStock(String csv) throws Exception {

		var result = mvc.post().with(Tokens.superuser()).uri("/api/imports/stock").contentType("text/csv").content(csv).exchange();

		assertThat(result).hasStatusOk();

		return JsonPath.read(result.getResponse().getContentAsString(), "$");
	}

	private Map<String, Object> stock(UUID productId) throws Exception {
		return JsonPath.read(mvc.get().with(Tokens.clerk()).uri("/api/inventory/{id}", productId).exchange().getResponse()
				.getContentAsString(), "$");
	}

	@SuppressWarnings("unchecked")
	private static List<Map<String, Object>> issues(Map<String, Object> report) {
		return (List<Map<String, Object>>) report.get("issues");
	}
}
