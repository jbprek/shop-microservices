package com.example.shop.catalog.adapter.in.web;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class OpenApiConfiguration {

	@Bean
	OpenAPI catalogOpenApi() {

		return new OpenAPI()
				// Relative: "Try it out" calls whichever host served the docs – the service itself or the API gateway
				.servers(List.of(new Server().url("/")))
				.info(new Info()
				.title("Catalog Service API")
				.version("v1")
				.description("""
						Product Catalog bounded context – what we sell, how it is categorised and at which list price.

						Every change is also published to Kafka topic `shop.catalog.products.v1` \
						(ProductRegistered, ProductPriceChanged, ProductDiscontinued). \
						Errors are RFC 9457 problem details."""));
	}
}
