package com.example.shop.gateway;

import static org.springframework.cloud.gateway.server.mvc.filter.BeforeFilterFunctions.uri;
import static org.springframework.cloud.gateway.server.mvc.handler.GatewayRouterFunctions.route;
import static org.springframework.cloud.gateway.server.mvc.handler.HandlerFunctions.http;

import java.util.Locale;
import java.util.Optional;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.servlet.function.RequestPredicate;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.ServerResponse;

/**
 * The web apps, by host name (docs/adr/0026): {@code shop.localhost:9090} serves the customer app, and so on
 * ({@link Frontends}). API paths stay with {@link GatewayRoutes} on every host, so a page may call the API on its own
 * host too. The apps' servers (nginx) are not in Eureka: each route goes to a fixed URL.
 * <p>
 * No rate limiting: a first page load fetches many static files, which would use up the per-client budget that
 * protects the API; nginx lets browsers cache the hashed files for a year.
 */
@Configuration(proxyBeanMethods = false)
class FrontendRoutes {

	@Bean
	@Order(Ordered.LOWEST_PRECEDENCE)
	RouterFunction<ServerResponse> webAppRoutes(Frontends frontends) {
		RouterFunction<ServerResponse> routes = request -> Optional.empty();
		for (var frontend : frontends.byHost().entrySet()) {
			var host = frontend.getKey();
			routes = routes.and(route("frontend-" + host).route(onHost(host), http())
					.before(uri(frontend.getValue()))
					.filter(GatewayRoutes.unavailableAs503("web app " + host))
					.build());
		}
		return routes;
	}

	/** The request's host name (without port) is {@code host}, and the path is not the API's. */
	static RequestPredicate onHost(String host) {
		return request -> {
			var name = request.uri().getHost();
			return name != null && name.toLowerCase(Locale.ROOT).equals(host) && !Frontends.isApiPath(request.path());
		};
	}
}
