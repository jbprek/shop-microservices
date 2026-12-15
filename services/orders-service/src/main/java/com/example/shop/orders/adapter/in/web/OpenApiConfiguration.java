package com.example.shop.orders.adapter.in.web;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class OpenApiConfiguration {

	@Bean
	OpenAPI ordersOpenApi() {

		return new OpenAPI()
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
