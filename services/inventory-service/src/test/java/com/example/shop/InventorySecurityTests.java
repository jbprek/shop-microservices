package com.example.shop;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.example.platform.events.Topics;

/**
 * Who may call what (docs/adr/0023): stock needs CLERK or above, imports SUPERUSER. A permitted call for an unknown
 * product answers 404, which shows it got past security.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
// Topics and dead-letter topics are created by kafka-init.sh in Docker; here by the embedded broker
@EmbeddedKafka(partitions = 1,
		topics = { Topics.CATALOG_PRODUCTS, Topics.ORDERS, Topics.INVENTORY_RESERVATIONS,
				Topics.CATALOG_PRODUCTS + ".inventory-service-dlt", Topics.ORDERS + ".inventory-service-dlt" })
class InventorySecurityTests {

	@Autowired MockMvcTester mvc;

	@Test
	void stockIsForClerksAndAbove() {

		assertThat(stock(null)).hasStatus(HttpStatus.UNAUTHORIZED);
		assertThat(stock(Tokens.customer("alice"))).hasStatus(HttpStatus.FORBIDDEN);
		assertThat(stock(Tokens.clerk())).hasStatus(HttpStatus.NOT_FOUND);
		assertThat(stock(Tokens.manager())).hasStatus(HttpStatus.NOT_FOUND);
		assertThat(stock(Tokens.superuser())).hasStatus(HttpStatus.NOT_FOUND);

		assertThat(mvc.get().uri("/api/inventory")).hasStatus(HttpStatus.UNAUTHORIZED);
		assertThat(mvc.post().with(Tokens.customer("alice")).uri("/api/inventory/{id}/receipts", UUID.randomUUID())
				.contentType(MediaType.APPLICATION_JSON).content("{ \"quantity\": 1 }")).hasStatus(HttpStatus.FORBIDDEN);
	}

	@Test
	void importsNeedASuperuser() {

		assertThat(importStock(null)).hasStatus(HttpStatus.UNAUTHORIZED);
		assertThat(importStock(Tokens.clerk())).hasStatus(HttpStatus.FORBIDDEN);
		assertThat(importStock(Tokens.manager())).hasStatus(HttpStatus.FORBIDDEN);
		assertThat(importStock(Tokens.superuser())).hasStatusOk();
	}

	private MockMvcTester.MockMvcRequestBuilder stock(RequestPostProcessor caller) {

		var request = mvc.get().uri("/api/inventory/{id}", UUID.randomUUID());
		return caller == null ? request : request.with(caller);
	}

	private MockMvcTester.MockMvcRequestBuilder importStock(RequestPostProcessor caller) {

		var request = mvc.post().uri("/api/imports/stock").contentType("text/csv").content("sku,onHand\n");
		return caller == null ? request : request.with(caller);
	}
}
