package com.example.shop.gateway;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;

import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.function.HandlerFilterFunction;
import org.springframework.web.servlet.function.HandlerFunction;
import org.springframework.web.servlet.function.ServerRequest;
import org.springframework.web.servlet.function.ServerResponse;

/**
 * Per-client rate limiting of every route ({@link GatewayRoutes}). Over the limit, the gateway answers {@code 429}
 * without calling the service; every answer carries {@value #REMAINING}.
 * <p>
 * Fails open: if the bucket store is unavailable, requests pass without limiting. Losing rate limiting is preferred to
 * losing the API. (Spring Cloud Gateway's own {@code Bucket4jFilterFunctions.rateLimit} fails the request instead.)
 */
@Component
class RateLimitFilter implements HandlerFilterFunction<ServerResponse, ServerResponse> {

	static final String REMAINING = "X-RateLimit-Remaining";

	private static final Logger log = LoggerFactory.getLogger(RateLimitFilter.class);
	private static final Duration WARNING_INTERVAL = Duration.ofSeconds(30);

	private final ClientRateLimiter limiter;
	private final AtomicReference<Instant> lastWarning = new AtomicReference<>(Instant.MIN);

	RateLimitFilter(ClientRateLimiter limiter) {
		this.limiter = limiter;
	}

	@Override
	public ServerResponse filter(ServerRequest request, HandlerFunction<ServerResponse> next) throws Exception {

		ClientRateLimiter.Decision decision;

		try {
			decision = limiter.tryConsume(clientKey(request));
		} catch (RuntimeException ex) {
			warnUnlimited(ex);
			return next.handle(request);
		}

		if (!decision.allowed()) {
			return ServerResponse.status(HttpStatus.TOO_MANY_REQUESTS).header(REMAINING, "0").build();
		}

		// On the servlet response, before the route writes it: the ServerResponse of a route may be read-only
		servletResponse().setHeader(REMAINING, Long.toString(decision.remaining()));

		return next.handle(request);
	}

	/**
	 * The client's IP address. {@code X-Forwarded-For} is ignored: any client could send it to get a fresh bucket.
	 * Behind a trusted load balancer, resolve the client from that header instead.
	 */
	static String clientKey(ServerRequest request) {
		return request.remoteAddress().map(address -> address.getAddress() == null ? address.getHostString()
				: address.getAddress().getHostAddress()).orElse("unknown");
	}

	private static HttpServletResponse servletResponse() {
		return ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getResponse();
	}

	/** At most one warning per interval: during an outage every request would log one. */
	private void warnUnlimited(RuntimeException ex) {

		var now = Instant.now();
		var last = lastWarning.get();

		if (now.isAfter(last.plus(WARNING_INTERVAL)) && lastWarning.compareAndSet(last, now)) {
			log.warn("Rate limiting unavailable, requests pass unlimited: {}", ex.toString());
		}
	}
}
