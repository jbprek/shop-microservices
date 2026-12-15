package com.example.shop.orders.adapter.in.web;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class OpenApiConfiguration {

	/** The bearer-token scheme operations refer to with {@code @SecurityRequirement} (docs/adr/0023). */
	static final String BEARER_JWT = "bearer-jwt";

	@Bean
	OpenAPI ordersOpenApi() {

		return new OpenAPI()
				// "Authorize" in Swagger UI takes a Keycloak access token (see README for getting one)
				.components(new Components().addSecuritySchemes(BEARER_JWT, new SecurityScheme()
						.type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
				// Relative: "Try it out" calls whichever host served the docs – the service itself or the API gateway
				.servers(List.of(new Server().url("/")))
				.info(new Info()
				.title("Orders Service API")
				.version("v1")
				.description("""
						Orders bounded context – customer orders and their lifecycle.

						Placing an order starts the stock-reservation saga: the order is `PLACED`, then becomes \
						`CONFIRMED` or `REJECTED` asynchronously once inventory has answered. Poll `GET /api/orders/{id}`. \
						Events are published to Kafka topic `shop.orders.orders.v1`. Errors are RFC 9457 problem details."""));
	}
}
