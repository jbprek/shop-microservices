package com.example.shop.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.sun.net.httpserver.HttpServer;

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
	@MockitoBean ClientRateLimiter rateLimiter;

	final HttpClient http = HttpClient.newHttpClient();

	@BeforeEach
	void allowRequests() {
		when(rateLimiter.tryConsume(anyString())).thenReturn(new ClientRateLimiter.Decision(true, 39));
	}

	@Test
	void routesEachApiPathToTheServiceOwningIt() throws Exception {

		assertRoutedTo("/api/products?size=5", "catalog", "/api/products");
		assertRoutedTo("/api/categories/123/children", "catalog", "/api/categories/123/children");
		assertRoutedTo("/api/imports/products", "catalog", "/api/imports/products");
		assertRoutedTo("/api/orders/42", "orders", "/api/orders/42");
		assertRoutedTo("/api/inventory", "inventory", "/api/inventory");
		assertRoutedTo("/api/imports/stock", "inventory", "/api/imports/stock");
	}

	@Test
	void servesEachServicesApiDocsUnderItsName() throws Exception {
		assertRoutedTo("/orders-service/v3/api-docs", "orders", "/v3/api-docs");
		assertRoutedTo("/inventory-service/v3/api-docs", "inventory", "/v3/api-docs");
	}

	@Test
	void doesNotRouteUnknownPaths() throws Exception {
		assertThat(get("/api/unknown").statusCode()).isEqualTo(404);
		assertThat(get("/catalog-service/actuator/env").statusCode()).isEqualTo(404);
	}

	@Test
	void listsAllServicesInTheSwaggerUi() throws Exception {

		var config = get("/v3/api-docs/swagger-config");

		assertThat(config.statusCode()).isEqualTo(200);
		assertThat(config.body()).contains("/catalog-service/v3/api-docs", "/orders-service/v3/api-docs",
				"/inventory-service/v3/api-docs");
	}

	@Test
	void generatesACorrelationIdAndPassesItOn() throws Exception {

		var response = get("/api/products");
		var requestId = response.headers().firstValue(CorrelationIdFilter.HEADER).orElseThrow();

		assertThat(requestId).matches("[0-9a-f-]{36}");
		assertThat(catalog.lastRequestId).isEqualTo(requestId);
	}

	@Test
	void keepsAWellFormedCorrelationIdAndReplacesOthers() throws Exception {

		var kept = send(request("/api/orders").header(CorrelationIdFilter.HEADER, "client-trace-1").GET());
		assertThat(kept.headers().firstValue(CorrelationIdFilter.HEADER)).hasValue("client-trace-1");
		assertThat(orders.lastRequestId).isEqualTo("client-trace-1");

		var replaced = send(request("/api/orders").header(CorrelationIdFilter.HEADER, "not valid; <script>").GET());
		assertThat(replaced.headers().firstValue(CorrelationIdFilter.HEADER).orElseThrow()).matches("[0-9a-f-]{36}");
		assertThat(orders.lastRequestId).isEqualTo(replaced.headers().firstValue(CorrelationIdFilter.HEADER).get());
	}

	@Test
	void reportsTheRemainingRequestsAndRejectsClientsOverTheirLimit() throws Exception {

		assertThat(get("/api/products").headers().firstValue(RateLimitFilter.REMAINING)).hasValue("39");

		when(rateLimiter.tryConsume(anyString())).thenReturn(new ClientRateLimiter.Decision(false, 0));
		catalog.lastRequestId = null;

		var rejected = get("/api/products");

		assertThat(rejected.statusCode()).isEqualTo(429);
		assertThat(rejected.headers().firstValue(RateLimitFilter.REMAINING)).hasValue("0");
		assertThat(rejected.headers().firstValue(CorrelationIdFilter.HEADER)).isPresent();
		assertThat(catalog.lastRequestId).as("the service was not called").isNull();
	}

	@Test
	void letsRequestsThroughWhenRateLimitingIsUnavailable() throws Exception {

		when(rateLimiter.tryConsume(anyString())).thenThrow(new IllegalStateException("Redis unavailable"));

		var response = get("/api/inventory");

		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(response.headers().firstValue(RateLimitFilter.REMAINING)).isEmpty();
	}

	@Test
	void answersCorsPreflightsForAllowedOriginsOnly() throws Exception {

		var allowed = send(request("/api/products").header("Origin", "http://localhost:3000")
				.header("Access-Control-Request-Method", "POST").method("OPTIONS", HttpRequest.BodyPublishers.noBody()));

		assertThat(allowed.statusCode()).isEqualTo(200);
		assertThat(allowed.headers().firstValue("Access-Control-Allow-Origin")).hasValue("http://localhost:3000");

		var other = send(request("/api/products").header("Origin", "https://evil.example")
				.header("Access-Control-Request-Method", "POST").method("OPTIONS", HttpRequest.BodyPublishers.noBody()));

		assertThat(other.statusCode()).isEqualTo(403);
	}

	private void assertRoutedTo(String uri, String service, String path) throws Exception {

		var response = get(uri);

		assertThat(response.statusCode()).as(uri).isEqualTo(200);
		assertThat(response.body()).isEqualTo("%s %s".formatted(service, path));
	}

	private HttpResponse<String> get(String uri) throws Exception {
		return send(request(uri).GET());
	}

	private HttpRequest.Builder request(String uri) {
		return HttpRequest.newBuilder(URI.create("http://localhost:" + port + uri));
	}

	private HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
		return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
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
