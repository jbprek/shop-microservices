package com.example.shop.orders.adapter.in.web;

import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

import com.example.platform.security.Roles;
import com.example.platform.security.ShopSecurity;

/**
 * Who may call the orders API (docs/adr/0023). Customers (USER) place orders and see or cancel their own; managers see,
 * cancel and complete everyone's. Which order a caller may see is checked in {@link OrderController}; here only the
 * roles. Roles above a rule's role pass too (SUPERUSER &gt; MANAGER, USER). Paths without a rule are denied.
 */
@Configuration(proxyBeanMethods = false)
class SecurityConfiguration {

	@Bean
	SecurityFilterChain ordersApi(HttpSecurity http, ShopSecurity shop) throws Exception {
		return shop.resourceServer(http, rules -> rules
				.requestMatchers(GET, "/api/orders/search").hasRole(Roles.MANAGER)
				.requestMatchers(POST, "/api/orders").hasRole(Roles.USER)
				.requestMatchers(POST, "/api/orders/*/complete").hasRole(Roles.MANAGER)
				.requestMatchers("/api/orders", "/api/orders/*", "/api/orders/*/cancel")
				.hasAnyRole(Roles.USER, Roles.MANAGER));
	}
}
