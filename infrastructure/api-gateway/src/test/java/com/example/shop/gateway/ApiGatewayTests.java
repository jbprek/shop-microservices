package com.example.shop.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.cloud.gateway.filter.ratelimit.RateLimiter;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;

import com.sun.net.httpserver.HttpServer;

import reactor.core.publisher.Mono;

/**
 * The gateway against stub services. Instead of Eureka, Spring Cloud's simple discovery client knows one instance per
 * service; instead of Redis, a mocked rate limiter decides.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = "eureka.client.enabled=false")
class ApiGatewayTests {

	static final StubService catalog = new StubService("catalog");
	static final StubService orders = new StubService("orders");
	static final StubService inventory = new StubService("inventory");

	@DynamicPropertySource
	static void services(DynamicPropertyRegistry registry) {
		registry.add("spring.cloud.discovery.client.simple.instances.catalog-service[0].uri", catalog::uri);
		registry.add("spring.cloud.discovery.client.simple.instances.orders-service[0].uri", orders::uri);
		registry.add("spring.cloud.discovery.client.simple.instances.inventory-service[0].uri", inventory::uri);
	}

	@AfterAll
	static void stopServices() {
		catalog.stop();
		orders.stop();
		inventory.stop();
	}

	@LocalServerPort int port;
	@MockitoBean RedisRateLimiter rateLimiter;

	WebTestClient web;

	@BeforeEach
	void setUp() {

		web = WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build();

		when(rateLimiter.isAllowed(anyString(), any()))
				.thenReturn(Mono.just(new RateLimiter.Response(true, Map.of("X-RateLimit-Remaining", "39"))));
	}

	@Test
	void routesEachApiPathToTheServiceOwningIt() {

		assertRoutedTo("/api/products?size=5", "catalog", "/api/products");
		assertRoutedTo("/api/categories/123/children", "catalog", "/api/categories/123/children");
		assertRoutedTo("/api/imports/products", "catalog", "/api/imports/products");
		assertRoutedTo("/api/orders/42", "orders", "/api/orders/42");
		assertRoutedTo("/api/inventory", "inventory", "/api/inventory");
		assertRoutedTo("/api/imports/stock", "inventory", "/api/imports/stock");
	}

	@Test
	void servesEachServicesApiDocsUnderItsName() {
		assertRoutedTo("/orders-service/v3/api-docs", "orders", "/v3/api-docs");
		assertRoutedTo("/inventory-service/v3/api-docs", "inventory", "/v3/api-docs");
	}

	@Test
	void doesNotRouteUnknownPaths() {
		web.get().uri("/api/unknown").exchange().expectStatus().isNotFound();
		web.get().uri("/catalog-service/actuator/env").exchange().expectStatus().isNotFound();
	}

	@Test
	void listsAllServicesInTheSwaggerUi() {
		web.get().uri("/v3/api-docs/swagger-config").exchange().expectStatus().isOk().expectBody(String.class)
				.value(config -> assertThat(config).contains("/catalog-service/v3/api-docs",
						"/orders-service/v3/api-docs", "/inventory-service/v3/api-docs"));
	}

	@Test
	void generatesACorrelationIdAndPassesItOn() {

		var response = web.get().uri("/api/products").exchange().expectStatus().isOk().returnResult(String.class);
		var requestId = response.getResponseHeaders().getFirst(CorrelationIdFilter.HEADER);

		assertThat(requestId).matches("[0-9a-f-]{36}");
		assertThat(catalog.lastRequestId).isEqualTo(requestId);
	}

	@Test
	void keepsAWellFormedCorrelationIdAndReplacesOthers() {

		web.get().uri("/api/orders").header(CorrelationIdFilter.HEADER, "client-trace-1").exchange()
				.expectHeader().valueEquals(CorrelationIdFilter.HEADER, "client-trace-1");
		assertThat(orders.lastRequestId).isEqualTo("client-trace-1");

		web.get().uri("/api/orders").header(CorrelationIdFilter.HEADER, "not valid; <script>").exchange()
				.expectHeader().value(CorrelationIdFilter.HEADER, id -> assertThat(id).matches("[0-9a-f-]{36}"));
	}

	@Test
	void rejectsClientsOverTheirRateLimit() {

		when(rateLimiter.isAllowed(anyString(), any()))
				.thenReturn(Mono.just(new RateLimiter.Response(false, Map.of("X-RateLimit-Remaining", "0"))));

		web.get().uri("/api/products").exchange()
				.expectStatus().isEqualTo(HttpStatus.TOO_MANY_REQUESTS)
				.expectHeader().valueEquals("X-RateLimit-Remaining", "0")
				.expectHeader().exists(CorrelationIdFilter.HEADER);
	}

	@Test
	void answersCorsPreflightsForAllowedOriginsOnly() {

		web.options().uri("/api/products")
				.header(HttpHeaders.ORIGIN, "http://localhost:3000")
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
				.exchange()
				.expectStatus().isOk()
				.expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:3000");

		web.options().uri("/api/products")
				.header(HttpHeaders.ORIGIN, "https://evil.example")
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
				.exchange()
				.expectStatus().isForbidden();
	}

	private void assertRoutedTo(String uri, String service, String path) {
		web.get().uri(uri).exchange().expectStatus().isOk().expectBody(String.class)
				.isEqualTo("%s %s".formatted(service, path));
	}

	/** A stand-in for a service: answers {@code <name> <path>} and remembers the correlation id it received. */
	static final class StubService {

		private final HttpServer server;
		volatile String lastRequestId;

		StubService(String name) {
			try {
				server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
			} catch (IOException ex) {
				throw new IllegalStateException(ex);
			}

			server.createContext("/", exchange -> {
				lastRequestId = exchange.getRequestHeaders().getFirst(CorrelationIdFilter.HEADER);
				var body = "%s %s".formatted(name, exchange.getRequestURI().getPath()).getBytes(StandardCharsets.UTF_8);
				exchange.sendResponseHeaders(200, body.length);
				try (var out = exchange.getResponseBody()) {
					out.write(body);
				}
			});
			server.start();
		}

		String uri() {
			return "http://localhost:" + server.getAddress().getPort();
		}

		void stop() {
			server.stop(0);
		}
	}
}
