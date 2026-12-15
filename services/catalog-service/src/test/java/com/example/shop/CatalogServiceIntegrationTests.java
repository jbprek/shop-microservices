package com.example.shop;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.example.platform.events.Topics;
import com.example.platform.events.catalog.ProductDiscontinued;
import com.example.platform.events.catalog.ProductPriceChanged;
import com.example.platform.events.catalog.ProductRegistered;
import com.jayway.jsonpath.JsonPath;

/**
 * REST in, Kafka out: verifies that every catalog change reaches the topic via the outbox, keyed by product id.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@EmbeddedKafka(partitions = 1, topics = Topics.CATALOG_PRODUCTS)
class CatalogServiceIntegrationTests {

	@Autowired MockMvcTester mvc;
	@Autowired EmbeddedKafkaBroker broker;
	@Value("${spring.kafka.properties.schema.registry.url}") String schemaRegistry;

	@Test
	void publishesProductLifecycleEvents() throws Exception {

		try (var probe = new TopicProbe(broker, schemaRegistry, Topics.CATALOG_PRODUCTS)) {

			var productId = registerProduct();

			var registered = probe.awaitEvent(ProductRegistered.class, productId);
			assertThat(registered.key()).isEqualTo(productId);

			assertThat(mvc.put().with(Tokens.clerk()).uri("/api/products/{id}/price", productId)
					.contentType(MediaType.APPLICATION_JSON)
					.content("{ \"price\": 5.20, \"currency\": \"EUR\" }"))
					.hasStatusOk();

			assertThat(probe.awaitEvent(ProductPriceChanged.class, productId).value().toString()).contains("price=5.2");

			assertThat(mvc.post().with(Tokens.clerk()).uri("/api/products/{id}/discontinue", productId)).hasStatusOk();

			probe.awaitEvent(ProductDiscontinued.class, productId);
		}
	}

	@Test
	void rejectsDuplicateSkuAndInvalidInput() throws Exception {

		var sku = "DUP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
		var body = """
				{ "sku": "%s", "name": "Mug", "price": 4.50, "currency": "EUR", "categoryId": "%s" }"""
				.formatted(sku, createCategory());

		assertThat(mvc.post().with(Tokens.clerk()).uri("/api/products").contentType(MediaType.APPLICATION_JSON).content(body))
				.hasStatus(HttpStatus.CREATED);
		assertThat(mvc.post().with(Tokens.clerk()).uri("/api/products").contentType(MediaType.APPLICATION_JSON).content(body))
				.hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
		assertThat(mvc.post().with(Tokens.clerk()).uri("/api/products").contentType(MediaType.APPLICATION_JSON).content("{}"))
				.hasStatus(HttpStatus.BAD_REQUEST);
	}

	@Test
	void servesOpenApiSpec() {
		assertThat(mvc.get().uri("/v3/api-docs")).hasStatusOk()
				.bodyJson().extractingPath("$.info.title").isEqualTo("Catalog Service API");
	}

	private String registerProduct() throws Exception {

		var sku = "MUG-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

		var result = mvc.post().with(Tokens.clerk()).uri("/api/products")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{ "sku": "%s", "name": "Coffee mug", "price": 4.50, "currency": "EUR", "categoryId": "%s" }"""
						.formatted(sku, createCategory()))
				.exchange();

		assertThat(result).hasStatus(HttpStatus.CREATED);

		return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
	}

	/** A fresh root category: a leaf until it gets children, so products may be assigned to it. */
	private String createCategory() throws Exception {

		var result = mvc.post().with(Tokens.clerk()).uri("/api/categories")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{ \"name\": \"Mugs-%s\" }".formatted(UUID.randomUUID()))
				.exchange();

		assertThat(result).hasStatus(HttpStatus.CREATED);

		return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
	}
}
