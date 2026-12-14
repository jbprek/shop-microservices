package com.example.shop.catalog.adapter.in.web;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class OpenApiConfiguration {

	@Bean
	OpenAPI catalogOpenApi() {

		return new OpenAPI().info(new Info()
				.title("Catalog Service API")
				.version("v1")
				.description("""
						Product Catalog bounded context – what we sell, how it is categorised and at which list price.

						Every change is also published to Kafka topic `shop.catalog.products.v1` \
						(ProductRegistered, ProductPriceChanged, ProductDiscontinued). \
						Errors are RFC 9457 problem details."""));
	}
}
