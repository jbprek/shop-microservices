package com.example.shop;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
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
import com.example.platform.kernel.Money;
import com.example.shop.orders.port.out.ProductReplicas;
import com.example.shop.orders.port.out.dto.ProductReplica;
import com.jayway.jsonpath.JsonPath;

/**
 * Who may see which order (docs/adr/0023): the customer is the token's subject; a customer sees and cancels only
 * their own orders, someone else's answers 404; managers see, cancel and complete every order; clerks have no access.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
// Topics and dead-letter topics are created by kafka-init.sh in Docker; here by the embedded broker
@EmbeddedKafka(partitions = 1,
		topics = { Topics.CATALOG_PRODUCTS, Topics.ORDERS, Topics.INVENTORY_RESERVATIONS,
				Topics.CATALOG_PRODUCTS + ".orders-service-dlt", Topics.INVENTORY_RESERVATIONS + ".orders-service-dlt" })
class OrdersSecurityTests {

	@Autowired MockMvcTester mvc;
	@Autowired ProductReplicas replicas;

	UUID productId = UUID.randomUUID();
	String customer = "customer-" + UUID.randomUUID();

	@BeforeEach
	void productExists() {
		replicas.save(new ProductReplica(productId, "Coffee mug", Money.of("4.50", "EUR"), true));
	}

	@Test
	void theCustomerIsTheCallerNotTheRequest() throws Exception {

		var result = place(Tokens.customer(customer)).exchange();

		assertThat(result).hasStatus(HttpStatus.CREATED).bodyJson().extractingPath("$.customerId").isEqualTo(customer);
	}

	@Test
	void onlyCustomersPlaceOrders() {

		assertThat(place(null)).hasStatus(HttpStatus.UNAUTHORIZED);
		assertThat(place(Tokens.clerk())).hasStatus(HttpStatus.FORBIDDEN);
		assertThat(place(Tokens.manager())).hasStatus(HttpStatus.FORBIDDEN);
		assertThat(place(Tokens.superuser())).hasStatus(HttpStatus.CREATED);
	}

	@Test
	void aCustomerSeesOnlyTheirOwnOrders() throws Exception {

		var orderId = placedOrder();

		assertThat(mvc.get().with(Tokens.customer(customer)).uri("/api/orders/{id}", orderId)).hasStatusOk();
		assertThat(mvc.get().with(Tokens.customer("someone-else")).uri("/api/orders/{id}", orderId))
				.hasStatus(HttpStatus.NOT_FOUND);
		assertThat(mvc.post().with(Tokens.customer("someone-else")).uri("/api/orders/{id}/cancel", orderId))
				.hasStatus(HttpStatus.NOT_FOUND);

		// customerId is ignored for customers: always their own orders
		assertThat(mvc.get().with(Tokens.customer("someone-else")).uri("/api/orders?customerId={c}", customer))
				.bodyJson().extractingPath("$").asArray().isEmpty();
		assertThat(mvc.get().with(Tokens.customer(customer)).uri("/api/orders"))
				.bodyJson().extractingPath("$[*].id").asArray().containsExactly(orderId);
	}

	@Test
	void managersSeeAndManageEveryOrder() throws Exception {

		var orderId = placedOrder();

		assertThat(mvc.get().with(Tokens.manager()).uri("/api/orders/{id}", orderId)).hasStatusOk();
		assertThat(mvc.get().with(Tokens.superuser()).uri("/api/orders/{id}", orderId)).hasStatusOk();
		assertThat(mvc.get().with(Tokens.manager()).uri("/api/orders?customerId={c}", customer))
				.bodyJson().extractingPath("$[*].id").asArray().containsExactly(orderId);
		assertThat(mvc.get().with(Tokens.manager()).uri("/api/orders")).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(mvc.post().with(Tokens.manager()).uri("/api/orders/{id}/cancel", orderId)).hasStatusOk();
	}

	@Test
	void onlyManagersCompleteOrders() throws Exception {

		var orderId = placedOrder();

		assertThat(mvc.post().with(Tokens.customer(customer)).uri("/api/orders/{id}/complete", orderId))
				.hasStatus(HttpStatus.FORBIDDEN);
		assertThat(mvc.post().with(Tokens.clerk()).uri("/api/orders/{id}/complete", orderId))
				.hasStatus(HttpStatus.FORBIDDEN);
		// Permitted, but a PLACED order cannot be completed yet
		assertThat(mvc.post().with(Tokens.manager()).uri("/api/orders/{id}/complete", orderId))
				.hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
	}

	@Test
	void clerksHaveNoAccessToOrders() throws Exception {

		var orderId = placedOrder();

		assertThat(mvc.get().with(Tokens.clerk()).uri("/api/orders/{id}", orderId)).hasStatus(HttpStatus.FORBIDDEN);
		assertThat(mvc.get().with(Tokens.clerk()).uri("/api/orders?customerId={c}", customer))
				.hasStatus(HttpStatus.FORBIDDEN);
		assertThat(mvc.get().uri("/api/orders/{id}", orderId)).hasStatus(HttpStatus.UNAUTHORIZED);
	}

	private String placedOrder() throws Exception {

		var result = place(Tokens.customer(customer)).exchange();
		assertThat(result).hasStatus(HttpStatus.CREATED);

		return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
	}

	private MockMvcTester.MockMvcRequestBuilder place(RequestPostProcessor caller) {

		var request = mvc.post().uri("/api/orders").contentType(MediaType.APPLICATION_JSON)
				.content("{ \"items\": [ { \"productId\": \"%s\", \"quantity\": 1 } ] }".formatted(productId));
		return caller == null ? request : request.with(caller);
	}
}
