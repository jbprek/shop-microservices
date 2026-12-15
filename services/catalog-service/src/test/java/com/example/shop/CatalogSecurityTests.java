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
 * Who may call what (docs/adr/0023): browsing is public, changes need CLERK or above, imports SUPERUSER. A permitted
 * call with an empty body fails validation (400), which shows it got past security.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@EmbeddedKafka(partitions = 1, topics = Topics.CATALOG_PRODUCTS)
class CatalogSecurityTests {

	@Autowired MockMvcTester mvc;

	@Test
	void anyoneCanBrowse() {

		assertThat(mvc.get().uri("/api/products")).hasStatusOk();
		assertThat(mvc.get().uri("/api/categories")).hasStatusOk();
		assertThat(mvc.get().uri("/api/products/{id}", UUID.randomUUID())).hasStatus(HttpStatus.NOT_FOUND);
	}

	@Test
	void changingTheCatalogNeedsAClerk() {

		assertThat(createProduct(null)).hasStatus(HttpStatus.UNAUTHORIZED)
				.bodyJson().extractingPath("$.title").isEqualTo("Authentication required");
		assertThat(createProduct(Tokens.customer("alice"))).hasStatus(HttpStatus.FORBIDDEN);

		assertThat(createProduct(Tokens.clerk())).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(createProduct(Tokens.manager())).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(createProduct(Tokens.superuser())).hasStatus(HttpStatus.BAD_REQUEST);

		assertThat(mvc.post().uri("/api/categories").contentType(MediaType.APPLICATION_JSON).content("{}"))
				.hasStatus(HttpStatus.UNAUTHORIZED);
		assertThat(mvc.post().with(Tokens.customer("alice")).uri("/api/products/{id}/discontinue", UUID.randomUUID()))
				.hasStatus(HttpStatus.FORBIDDEN);
		assertThat(mvc.put().with(Tokens.customer("alice")).uri("/api/products/{id}/price", UUID.randomUUID())
				.contentType(MediaType.APPLICATION_JSON).content("{}")).hasStatus(HttpStatus.FORBIDDEN);
	}

	@Test
	void importsNeedASuperuser() {

		assertThat(importCategories(null)).hasStatus(HttpStatus.UNAUTHORIZED);
		assertThat(importCategories(Tokens.customer("alice"))).hasStatus(HttpStatus.FORBIDDEN);
		assertThat(importCategories(Tokens.clerk())).hasStatus(HttpStatus.FORBIDDEN);
		assertThat(importCategories(Tokens.manager())).hasStatus(HttpStatus.FORBIDDEN);
		assertThat(importCategories(Tokens.superuser())).hasStatusOk();
	}

	@Test
	void anInvalidTokenIsRejected() {
		assertThat(mvc.get().uri("/api/products").header("Authorization", "Bearer not-a-jwt"))
				.hasStatus(HttpStatus.UNAUTHORIZED);
	}

	@Test
	void healthAndApiDocsArePublicButOtherActuatorEndpointsAreNot() {

		assertThat(mvc.get().uri("/actuator/health")).hasStatusOk();
		assertThat(mvc.get().uri("/v3/api-docs")).hasStatusOk();
		assertThat(mvc.get().uri("/actuator/env").with(Tokens.superuser())).hasStatus(HttpStatus.FORBIDDEN);
	}

	private MockMvcTester.MockMvcRequestBuilder createProduct(RequestPostProcessor caller) {

		var request = mvc.post().uri("/api/products").contentType(MediaType.APPLICATION_JSON).content("{}");
		return caller == null ? request : request.with(caller);
	}

	private MockMvcTester.MockMvcRequestBuilder importCategories(RequestPostProcessor caller) {

		var request = mvc.post().uri("/api/imports/categories").contentType("text/csv").content("path\n");
		return caller == null ? request : request.with(caller);
	}
}
