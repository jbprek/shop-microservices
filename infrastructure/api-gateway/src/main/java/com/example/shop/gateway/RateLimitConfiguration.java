package com.example.shop.gateway;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import reactor.core.publisher.Mono;

/**
 * Per-client rate limiting of the API routes (the {@code RequestRateLimiter} default filter in application.yml).
 * Token buckets live in Redis, so the limit holds across gateway instances. If Redis is unavailable the limiter lets
 * requests through: losing rate limiting is preferred to losing the API.
 */
@Configuration(proxyBeanMethods = false)
class RateLimitConfiguration {

	/**
	 * A client is identified by its IP address. {@code X-Forwarded-For} is ignored: any client could send it to get a
	 * fresh bucket. Behind a trusted load balancer, resolve the client from that header instead.
	 */
	@Bean
	KeyResolver clientKeyResolver() {
		return exchange -> {
			var address = exchange.getRequest().getRemoteAddress();
			return Mono.just(address == null || address.getAddress() == null ? "unknown"
					: address.getAddress().getHostAddress());
		};
	}

	/**
	 * @param replenishRate tokens added per second, i.e. the sustained requests per second per client
	 * @param burstCapacity bucket size, i.e. the requests a client may send at once
	 */
	@Bean
	RedisRateLimiter shopRateLimiter(@Value("${shop.rate-limit.replenish-rate:20}") int replenishRate,
			@Value("${shop.rate-limit.burst-capacity:40}") int burstCapacity) {
		return new RedisRateLimiter(replenishRate, burstCapacity, 1);
	}
}
