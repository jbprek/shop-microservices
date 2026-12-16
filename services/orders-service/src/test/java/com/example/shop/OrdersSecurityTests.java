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
		assertThat(result).bodyJson().extractingPath("$.customerName").as("preferred_username").isEqualTo(customer);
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
	void managersSearchAllOrdersByStatusAndCustomerName() throws Exception {

		var first = placedOrder();
		var second = placedOrder();
		var someoneElses = placed(Tokens.customer("other-" + UUID.randomUUID()));

		// newest first; the customer filter ignores case and matches part of the name
		assertThat(mvc.get().with(Tokens.manager()).uri("/api/orders/search?customer={c}", customer.toUpperCase()))
				.bodyJson().satisfies(page -> {
					assertThat(page).extractingPath("$.content[*].id").asArray().containsExactly(second, first);
					assertThat(page).extractingPath("$.totalElements").isEqualTo(2);
				});
		assertThat(mvc.get().with(Tokens.superuser()).uri("/api/orders/search?customer={c}&size=1&page=1",
				customer.substring(3, 15))).bodyJson().satisfies(page -> {
					assertThat(page).extractingPath("$.content[*].id").asArray().containsExactly(first);
					assertThat(page).extractingPath("$.hasNext").isEqualTo(false);
				});

		assertThat(mvc.get().with(Tokens.manager()).uri("/api/orders/search?status=placed&size=100"))
				.bodyJson().extractingPath("$.content[*].id").asArray().contains(first, second, someoneElses);
		assertThat(mvc.get().with(Tokens.manager()).uri("/api/orders/search?status=COMPLETED&customer={c}", customer))
				.bodyJson().extractingPath("$.totalElements").isEqualTo(0);
	}

	@Test
	void searchRejectsAnUnknownStatusAndIsForManagersOnly() {

		assertThat(mvc.get().with(Tokens.manager()).uri("/api/orders/search?status=LOST"))
				.hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.detail")
				.isEqualTo("Unknown order status: LOST");
		assertThat(mvc.get().with(Tokens.manager()).uri("/api/orders/search?size=0")).hasStatus(HttpStatus.BAD_REQUEST);

		assertThat(mvc.get().uri("/api/orders/search")).hasStatus(HttpStatus.UNAUTHORIZED);
		assertThat(mvc.get().with(Tokens.customer(customer)).uri("/api/orders/search")).hasStatus(HttpStatus.FORBIDDEN);
		assertThat(mvc.get().with(Tokens.clerk()).uri("/api/orders/search")).hasStatus(HttpStatus.FORBIDDEN);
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
		return placed(Tokens.customer(customer));
	}

	private String placed(RequestPostProcessor caller) throws Exception {

		var result = place(caller).exchange();
		assertThat(result).hasStatus(HttpStatus.CREATED);

		return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
	}

	private MockMvcTester.MockMvcRequestBuilder place(RequestPostProcessor caller) {

		var request = mvc.post().uri("/api/orders").contentType(MediaType.APPLICATION_JSON)
				.content("{ \"items\": [ { \"productId\": \"%s\", \"quantity\": 1 } ] }".formatted(productId));
		return caller == null ? request : request.with(caller);
	}
}
