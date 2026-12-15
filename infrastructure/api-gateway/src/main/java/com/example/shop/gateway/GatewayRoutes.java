package com.example.shop.gateway;

import static org.springframework.cloud.gateway.server.mvc.filter.BeforeFilterFunctions.rewritePath;
import static org.springframework.cloud.gateway.server.mvc.filter.LoadBalancerFilterFunctions.lb;
import static org.springframework.cloud.gateway.server.mvc.handler.GatewayRouterFunctions.route;
import static org.springframework.cloud.gateway.server.mvc.handler.HandlerFunctions.http;
import static org.springframework.web.servlet.function.RequestPredicates.path;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.servlet.function.HandlerFilterFunction;
import org.springframework.web.servlet.function.RequestPredicate;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.ServerRequest;
import org.springframework.web.servlet.function.ServerResponse;

/**
 * The gateway's routes (docs/adr/0020). Routes are by API path, so clients see one API; {@code lb(service)} resolves
 * the service in Eureka and balances across its instances. Every route gets the same edge filters through
 * {@link #toService}. A service owning a new path prefix needs a route here.
 * <p>
 * Filters wrap each other in the order they are added, the first being the outermost: error mapping, then rate
 * limiting, then load balancing.
 */
@Configuration(proxyBeanMethods = false)
class GatewayRoutes {

	private static final Logger log = LoggerFactory.getLogger(GatewayRoutes.class);

	private final RateLimitFilter rateLimit;

	GatewayRoutes(RateLimitFilter rateLimit) {
		this.rateLimit = rateLimit;
	}

	@Bean
	RouterFunction<ServerResponse> catalogRoutes() {
		return toService("catalog-service", path("/api/products/**").or(path("/api/categories/**"))
				.or(path("/api/imports/categories")).or(path("/api/imports/products")));
	}

	@Bean
	RouterFunction<ServerResponse> ordersRoutes() {
		return toService("orders-service", path("/api/orders/**"));
	}

	@Bean
	RouterFunction<ServerResponse> inventoryRoutes() {
		return toService("inventory-service", path("/api/inventory/**").or(path("/api/imports/stock")));
	}

	/**
	 * Each service's OpenAPI document under {@code /<service>/v3/api-docs}, for the Swagger UI of all services
	 * ({@code springdoc.swagger-ui.urls}).
	 */
	@Bean
	RouterFunction<ServerResponse> apiDocsRoutes() {
		return apiDocs("catalog-service").and(apiDocs("orders-service")).and(apiDocs("inventory-service"));
	}

	private RouterFunction<ServerResponse> apiDocs(String service) {
		return route(service + "-api-docs")
				.route(path("/" + service + "/v3/api-docs"), http())
				.before(rewritePath("/" + service + "/(?<path>.*)", "/${path}"))
				.filter(unavailableAs503(service))
				.filter(rateLimit)
				.filter(lb(service))
				.build();
	}

	private RouterFunction<ServerResponse> toService(String service, RequestPredicate paths) {
		return route(service).route(paths, http())
				.filter(unavailableAs503(service))
				.filter(rateLimit)
				.filter(lb(service))
				.build();
	}

	private static HandlerFilterFunction<ServerResponse, ServerResponse> unavailableAs503(String service) {
		return (request, next) -> {
			try {
				return next.handle(request);
			} catch (HttpStatusCodeException | ResourceAccessException ex) {
				return unavailable(service, ex, request);
			}
		};
	}

	/**
	 * The service has no instance in the registry (not started, DOWN, or not yet in the gateway's copy) or its instance
	 * cannot be reached (stopped, not yet expired from the registry). Responses of a reachable service, errors
	 * included, are passed through unchanged and never end up here.
	 */
	private static ServerResponse unavailable(String service, Throwable ex, ServerRequest request) {

		log.warn("{} {} → 503: {} unavailable ({})", request.method(), request.path(), service, ex.getMessage());

		var problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
				"%s is not available; try again shortly".formatted(service));
		problem.setTitle("Service unavailable");

		return ServerResponse.status(HttpStatus.SERVICE_UNAVAILABLE).header(HttpHeaders.RETRY_AFTER, "5")
				.contentType(MediaType.APPLICATION_PROBLEM_JSON).body(problem);
	}
}
