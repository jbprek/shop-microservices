package com.example.shop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.example.platform.events.Topics;
import com.example.shop.inventory.port.in.InventoryManagement;

/**
 * Concurrent receipts for one stock item conflict on its optimistic lock. {@code @Retryable} on the web adapter runs
 * the losing requests again, each in a new transaction, so every request succeeds and no receipt is lost. Real HTTP
 * requests on a real server port, so the requests truly run in parallel. The mocked decoder accepts any token as a
 * clerk's.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
// Topics and dead-letter topics are created by kafka-init.sh in Docker; here by the embedded broker
@EmbeddedKafka(partitions = 1,
		topics = { Topics.CATALOG_PRODUCTS, Topics.ORDERS, Topics.INVENTORY_RESERVATIONS,
				Topics.CATALOG_PRODUCTS + ".inventory-service-dlt", Topics.ORDERS + ".inventory-service-dlt" })
class ConcurrentUpdateIntegrationTests {

	static final int REQUESTS = 4;

	@LocalServerPort int port;
	@Autowired InventoryManagement inventory;
	@MockitoBean JwtDecoder jwtDecoder;

	HttpClient http = HttpClient.newHttpClient();

	@Test
	void concurrentReceiptsAreRetriedAndAllCounted() throws Exception {

		when(jwtDecoder.decode(anyString())).thenReturn(Jwt.withTokenValue("clerk-token").header("alg", "RS256")
				.subject("clara").issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(300))
				.claim("realm_access", Map.of("roles", List.of("clerk"))).build());

		var productId = UUID.randomUUID();
		inventory.startTracking(productId, "CONC-" + productId.toString().substring(0, 8));

		var start = new CountDownLatch(1);

		try (var executor = Executors.newFixedThreadPool(REQUESTS)) {

			var results = IntStream.range(0, REQUESTS)
					.mapToObj(i -> executor.submit((Callable<Integer>) () -> {
						start.await();
						return receive(productId, 5);
					}))
					.toList();

			start.countDown();

			for (var result : results) {
				assertThat(result.get()).isEqualTo(200);
			}
		}

		assertThat(inventory.find(productId).orElseThrow().onHand()).isEqualTo(REQUESTS * 5);
	}

	private int receive(UUID productId, int quantity) throws Exception {

		var request = HttpRequest.newBuilder(URI.create("http://localhost:%d/api/inventory/%s/receipts".formatted(port,
				productId)))
				.header("Content-Type", "application/json")
				.header("Authorization", "Bearer clerk-token")
				.POST(HttpRequest.BodyPublishers.ofString("{ \"quantity\": %d }".formatted(quantity)))
				.build();

		return http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
	}
}
