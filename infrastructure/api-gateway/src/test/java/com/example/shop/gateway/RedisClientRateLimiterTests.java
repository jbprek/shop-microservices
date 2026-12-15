package com.example.shop.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.ServerSocket;
import java.time.Duration;

import org.junit.jupiter.api.Test;

/**
 * Without Redis: the limiter must fail fast (so the filter can let the request through) and must not try to connect on
 * every request. With Redis it is exercised by the Docker Compose stack.
 */
class RedisClientRateLimiterTests {

	@Test
	void failsFastWhenRedisIsUnreachableAndWaitsBeforeReconnecting() throws Exception {

		var limiter = new RedisClientRateLimiter("redis://localhost:" + unusedPort(), "secret", Duration.ofMillis(100), 20,
				40);

		try {
			var started = System.nanoTime();
			assertThatThrownBy(() -> limiter.tryConsume("10.0.0.1")).isInstanceOf(RuntimeException.class);
			assertThat(Duration.ofNanos(System.nanoTime() - started)).isLessThan(Duration.ofSeconds(2));

			// Within the reconnect delay: no new connection attempt
			assertThatThrownBy(() -> limiter.tryConsume("10.0.0.1")).isInstanceOf(IllegalStateException.class)
					.hasMessageContaining("next connection attempt");
		} finally {
			limiter.destroy();
		}
	}

	private static int unusedPort() throws IOException {
		try (var socket = new ServerSocket(0)) {
			return socket.getLocalPort();
		}
	}
}
