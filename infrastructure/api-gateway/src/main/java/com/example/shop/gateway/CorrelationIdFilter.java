package com.example.shop.gateway;

import java.io.IOException;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Gives every request a correlation id in {@value #HEADER}: a well-formed id sent by the client is kept, otherwise a
 * new one is generated. The id is passed to the service and returned to the client, and each request is logged with
 * it, so a client report can be matched to the gateway's and the service's logs.
 * <p>
 * First of all filters, so that even requests rejected by CORS or the rate limiter carry the id.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class CorrelationIdFilter extends OncePerRequestFilter {

	static final String HEADER = "X-Request-Id";

	/** Restrictive on purpose: the value ends up in logs and in the services' requests. */
	private static final Pattern VALID = Pattern.compile("[A-Za-z0-9-]{1,64}");

	private static final Logger log = LoggerFactory.getLogger(CorrelationIdFilter.class);

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {

		var requestId = requestId(request.getHeader(HEADER));
		var started = System.nanoTime();

		response.setHeader(HEADER, requestId);

		try {
			chain.doFilter(new WithRequestId(request, requestId), response);
		} finally {
			log.info("{} {} {} → {} in {} ms", requestId, request.getMethod(), request.getRequestURI(),
					response.getStatus(), (System.nanoTime() - started) / 1_000_000);
		}
	}

	static String requestId(String incoming) {
		return incoming != null && VALID.matcher(incoming).matches() ? incoming : UUID.randomUUID().toString();
	}

	/** The request as the gateway forwards it: with the (possibly replaced) correlation id. */
	private static final class WithRequestId extends HttpServletRequestWrapper {

		private final String requestId;

		WithRequestId(HttpServletRequest request, String requestId) {
			super(request);
			this.requestId = requestId;
		}

		@Override
		public String getHeader(String name) {
			return HEADER.equalsIgnoreCase(name) ? requestId : super.getHeader(name);
		}

		@Override
		public Enumeration<String> getHeaders(String name) {
			return HEADER.equalsIgnoreCase(name) ? Collections.enumeration(List.of(requestId))
					: super.getHeaders(name);
		}

		@Override
		public Enumeration<String> getHeaderNames() {

			var names = Collections.list(super.getHeaderNames());

			if (names.stream().noneMatch(HEADER::equalsIgnoreCase)) {
				names.add(HEADER);
			}

			return Collections.enumeration(names);
		}
	}
}
