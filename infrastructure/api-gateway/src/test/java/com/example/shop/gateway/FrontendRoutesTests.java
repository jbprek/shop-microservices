package com.example.shop.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.example.shop.gateway.ApiGatewayTests.StubService;

/**
 * The web apps by host name (docs/adr/0026). The app's host here is {@code localhost}; the same gateway reached as
 * {@code 127.0.0.1} stands for any other host. (The JDK client does not let a test set the {@code Host} header.)
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = "eureka.client.enabled=false")
class FrontendRoutesTests {

	static final StubService app = new StubService("app");
	static final StubService catalog = new StubService("catalog");
	static final StubService orders = new StubService("orders");

	@DynamicPropertySource
	static void services(DynamicPropertyRegistry registry) {
		registry.add("shop.frontends", () -> "LocalHost=" + app.uri());
		registry.add("spring.cloud.discovery.client.simple.instances.catalog-service[0].uri", catalog::uri);
		registry.add("spring.cloud.discovery.client.simple.instances.orders-service[0].uri", orders::uri);
	}

	@AfterAll
	static void stopServices() {
		app.stop();
		catalog.stop();
		orders.stop();
	}

	@LocalServerPort int port;
	@MockitoBean ClientRateLimiter rateLimiter;
	@MockitoBean JwtDecoder jwtDecoder;

	final HttpClient http = HttpClient.newHttpClient();

	@BeforeEach
	void allowRequests() {
		when(rateLimiter.tryConsume(anyString())).thenReturn(new ClientRateLimiter.Decision(true, 39));
		TestTokens.acceptOnlyTheValidToken(jwtDecoder);
	}

	@Test
	void servesTheAppsFilesOnItsHostWithoutTokenOrRateLimit() throws Exception {

		assertThat(get("localhost", "/")).isEqualTo("200 app /");
		assertThat(get("localhost", "/assets/index-abc.js")).isEqualTo("200 app /assets/index-abc.js");
		// A deep link: the app's server answers it with index.html
		assertThat(get("localhost", "/orders/42")).isEqualTo("200 app /orders/42");
		assertThat(app.lastAuthorization).isNull();
		verify(rateLimiter, never()).tryConsume(anyString());
	}

	@Test
	void keepsTheApiOnTheAppsHost() throws Exception {

		assertThat(get("localhost", "/api/products")).isEqualTo("200 catalog /api/products");
		assertThat(get("localhost", "/catalog-service/v3/api-docs")).isEqualTo("200 catalog /v3/api-docs");
		assertThat(get("localhost", "/api/orders")).as("the API still needs a token").startsWith("401");
	}

	@Test
	void servesNothingButTheApiOnOtherHosts() throws Exception {

		// Refused before routing; without a token, as 401
		assertThat(get("127.0.0.1", "/")).startsWith("401");
		assertThat(get("127.0.0.1", "/api/products")).isEqualTo("200 catalog /api/products");
	}

	@Test
	void servesTheAppsFilesForReadingOnly() throws Exception {

		var post = http.send(HttpRequest.newBuilder(uri("localhost", "/")).POST(HttpRequest.BodyPublishers.noBody())
				.build(), HttpResponse.BodyHandlers.ofString());

		assertThat(post.statusCode()).as("refused: only GET and HEAD are public").isEqualTo(401);
		assertThat(app.lastAuthorization).isNull();
	}

	@Test
	void rejectsAMalformedSetting() {

		assertThat(Frontends.parse("")).isEmpty();
		assertThat(Frontends.parse(" a.localhost = http://a:8080 , B.localhost=https://b ")).containsOnlyKeys("a.localhost",
				"b.localhost");
		assertThatIllegalArgumentException().isThrownBy(() -> Frontends.parse("a.localhost"));
		assertThatIllegalArgumentException().isThrownBy(() -> Frontends.parse("a.localhost=ftp://x"));
		assertThatIllegalArgumentException().isThrownBy(() -> Frontends.parse("a.localhost:9090=http://x"));
	}

	@Test
	void knowsTheApiPaths() {

		assertThat(Frontends.isApiPath("/api")).isTrue();
		assertThat(Frontends.isApiPath("/api/orders")).isTrue();
		assertThat(Frontends.isApiPath("/orders-service/v3/api-docs")).isTrue();
		assertThat(Frontends.isApiPath("/apidocs")).isFalse();
		assertThat(Frontends.isApiPath("/orders")).isFalse();
	}

	/** "status body" */
	private String get(String host, String path) throws Exception {
		var response = http.send(HttpRequest.newBuilder(uri(host, path)).GET().build(),
				HttpResponse.BodyHandlers.ofString());
		return response.statusCode() + " " + response.body();
	}

	private URI uri(String host, String path) {
		return URI.create("http://%s:%d%s".formatted(host, port, path));
	}
}
