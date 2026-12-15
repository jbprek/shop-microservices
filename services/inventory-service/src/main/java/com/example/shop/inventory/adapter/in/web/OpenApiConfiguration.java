package com.example.shop.inventory.adapter.in.web;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class OpenApiConfiguration {

	@Bean
	OpenAPI inventoryOpenApi() {

		return new OpenAPI()
				// Relative: "Try it out" calls whichever host served the docs – the service itself or the API gateway
				.servers(List.of(new Server().url("/")))
				.info(new Info()
				.title("Inventory Service API")
				.version("v1")
				.description("""
						Inventory bounded context – stock per product: on hand, reserved, available.

						Stock is reserved and released in reaction to order events; reservation outcomes are \
						published to Kafka topic `shop.inventory.reservations.v1`. Errors are RFC 9457 problem details."""));
	}
}
