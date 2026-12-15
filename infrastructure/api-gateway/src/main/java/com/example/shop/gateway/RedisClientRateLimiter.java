package com.example.shop.gateway;

import java.time.Duration;
import java.time.Instant;

import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.distributed.ExpirationAfterWriteStrategy;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import io.github.bucket4j.redis.lettuce.Bucket4jLettuce;
import io.lettuce.core.ClientOptions;
import io.lettuce.core.RedisClient;
import io.lettuce.core.RedisCredentials;
import io.lettuce.core.RedisCredentialsProvider;
import io.lettuce.core.RedisURI;
import io.lettuce.core.SocketOptions;
import io.lettuce.core.TimeoutOptions;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.codec.ByteArrayCodec;
import io.lettuce.core.codec.RedisCodec;
import io.lettuce.core.codec.StringCodec;

/**
 * Token buckets per client in Redis (Bucket4j), so the limit holds across gateway instances: {@code burstCapacity}
 * requests at once, refilled at {@code replenishRate} per second.
 * <p>
 * Connects lazily: the gateway starts and serves (unlimited) while Redis is down. After a failed connection attempt it
 * waits {@link #RECONNECT_DELAY} before trying again, so an outage does not add a connect timeout to every request.
 * Redis calls time out after {@code shop.rate-limit.redis-timeout}.
 */
@Component
class RedisClientRateLimiter implements ClientRateLimiter, DisposableBean {

	static final Duration RECONNECT_DELAY = Duration.ofSeconds(5);

	private final RedisClient client;
	private final BucketConfiguration configuration;

	private StatefulRedisConnection<String, byte[]> connection;
	private ProxyManager<String> buckets;
	private Instant nextAttempt = Instant.MIN;

	RedisClientRateLimiter(@Value("${shop.rate-limit.redis-url}") String redisUrl,
			@Value("${shop.rate-limit.redis-password:}") String redisPassword,
			@Value("${shop.rate-limit.redis-timeout:100ms}") Duration timeout,
			@Value("${shop.rate-limit.replenish-rate:20}") long replenishRate,
			@Value("${shop.rate-limit.burst-capacity:40}") long burstCapacity) {

		var uri = RedisURI.create(redisUrl);
		uri.setTimeout(timeout);

		if (!redisPassword.isEmpty()) {
			var credentials = RedisCredentials.just(null, redisPassword);
			uri.setCredentialsProvider(RedisCredentialsProvider.from(() -> credentials));
		}

		this.client = RedisClient.create(uri);
		this.client.setOptions(ClientOptions.builder()
				.socketOptions(SocketOptions.builder().connectTimeout(timeout).build())
				.timeoutOptions(TimeoutOptions.enabled(timeout))
				// Fail requests while disconnected instead of queueing them until Redis is back
				.disconnectedBehavior(ClientOptions.DisconnectedBehavior.REJECT_COMMANDS)
				.build());

		this.configuration = BucketConfiguration.builder()
				.addLimit(Bandwidth.builder().capacity(burstCapacity)
						.refillGreedy(replenishRate, Duration.ofSeconds(1)).build())
				.build();
	}

	@Override
	public Decision tryConsume(String clientKey) {

		var probe = buckets().getProxy("rate-limit:" + clientKey, () -> configuration).tryConsumeAndReturnRemaining(1);

		return new Decision(probe.isConsumed(), probe.getRemainingTokens());
	}

	private synchronized ProxyManager<String> buckets() {

		if (buckets != null) {
			return buckets;
		}

		if (Instant.now().isBefore(nextAttempt)) {
			throw new IllegalStateException("Redis unavailable; next connection attempt at " + nextAttempt);
		}

		try {
			connection = client.connect(RedisCodec.of(StringCodec.UTF8, ByteArrayCodec.INSTANCE));
			buckets = Bucket4jLettuce.casBasedBuilder(connection)
					// Idle buckets disappear from Redis once they would be full again anyway
					.expirationAfterWrite(ExpirationAfterWriteStrategy.basedOnTimeForRefillingBucketUpToMax(
							Duration.ofSeconds(10)))
					.build();
			return buckets;
		} catch (RuntimeException ex) {
			nextAttempt = Instant.now().plus(RECONNECT_DELAY);
			throw ex;
		}
	}

	@Override
	public void destroy() {

		if (connection != null) {
			connection.close();
		}

		client.shutdown();
	}
}
