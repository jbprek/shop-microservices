package com.example.shop.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * A service without a registered instance (orders) or whose registered instance does not answer (inventory, e.g.
 * stopped but not yet expired from the registry): the gateway answers {@code 503} with a problem detail.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = "eureka.client.enabled=false")
class UnavailableServiceTests {

	@DynamicPropertySource
	static void services(DynamicPropertyRegistry registry) {
		registry.add("spring.cloud.discovery.client.simple.instances.inventory-service[0].uri",
				() -> "http://localhost:" + unusedPort());
	}

	@LocalServerPort int port;
	@MockitoBean ClientRateLimiter rateLimiter;
	@MockitoBean JwtDecoder jwtDecoder;

	@BeforeEach
	void allowRequests() {
		when(rateLimiter.tryConsume(anyString())).thenReturn(new ClientRateLimiter.Decision(true, 39));
		TestTokens.acceptOnlyTheValidToken(jwtDecoder);
	}

	@Test
	void answers503WhenNoInstanceIsRegistered() throws Exception {
		assertUnavailable("/api/orders/42", "orders-service");
	}

	@Test
	void answers503WhenTheInstanceDoesNotAnswer() throws Exception {
		assertUnavailable("/api/inventory", "inventory-service");
		assertUnavailable("/inventory-service/v3/api-docs", "inventory-service");
	}

	private void assertUnavailable(String uri, String service) throws Exception {

		var response = HttpClient.newHttpClient().send(
				HttpRequest.newBuilder(URI.create("http://localhost:" + port + uri))
						.header("Authorization", TestTokens.BEARER_VALID).GET().build(),
				HttpResponse.BodyHandlers.ofString());

		assertThat(response.statusCode()).isEqualTo(503);
		assertThat(response.headers().firstValue("Retry-After")).hasValue("5");
		assertThat(response.headers().firstValue("Content-Type")).hasValue("application/problem+json");
		assertThat(response.body()).contains(service + " is not available");
	}

	private static int unusedPort() {
		try (var socket = new ServerSocket(0)) {
			return socket.getLocalPort();
		} catch (IOException ex) {
			throw new IllegalStateException(ex);
		}
	}
}
