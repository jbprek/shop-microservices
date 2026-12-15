package com.example.shop.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Single entry point for clients (docs/adr/0020). Routes {@code /api/**} to the services found in Eureka and adds the
 * edge concerns: rate limiting, CORS, correlation ids and one Swagger UI for all services. Routes are configured in
 * {@code application.yml}.
 */
@SpringBootApplication
public class ApiGatewayApplication {

	public static void main(String[] args) {
		SpringApplication.run(ApiGatewayApplication.class, args);
	}
}
