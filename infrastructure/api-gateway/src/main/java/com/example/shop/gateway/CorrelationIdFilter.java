package com.example.shop.gateway;

import java.util.UUID;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;

import reactor.core.publisher.Mono;

/**
 * Gives every routed request a correlation id in {@value #HEADER}: a well-formed id sent by the client is kept,
 * otherwise a new one is generated. The id is passed to the service and returned to the client, and each request is
 * logged with it, so a client report can be matched to the gateway's and the service's logs.
 */
@Component
class CorrelationIdFilter implements GlobalFilter, Ordered {

	static final String HEADER = "X-Request-Id";

	/** Restrictive on purpose: the value ends up in logs and in the services' requests. */
	private static final Pattern VALID = Pattern.compile("[A-Za-z0-9-]{1,64}");

	private static final Logger log = LoggerFactory.getLogger(CorrelationIdFilter.class);

	@Override
	public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {

		var requestId = requestId(exchange.getRequest().getHeaders().getFirst(HEADER));
		var request = exchange.getRequest().mutate().headers(headers -> headers.set(HEADER, requestId)).build();
		var started = System.nanoTime();

		exchange.getResponse().getHeaders().set(HEADER, requestId);

		return chain.filter(exchange.mutate().request(request).build())
				.doFinally(signal -> log.info("{} {} {} → {} in {} ms", requestId, request.getMethod(),
						request.getPath(), exchange.getResponse().getStatusCode(),
						(System.nanoTime() - started) / 1_000_000));
	}

	/** Before every other filter, so that even requests rejected by the rate limiter carry the id. */
	@Override
	public int getOrder() {
		return Ordered.HIGHEST_PRECEDENCE;
	}

	static String requestId(String incoming) {
		return incoming != null && VALID.matcher(incoming).matches() ? incoming : UUID.randomUUID().toString();
	}
}
