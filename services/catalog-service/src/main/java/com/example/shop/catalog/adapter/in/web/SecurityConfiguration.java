package com.example.shop.catalog.adapter.in.web;

import static org.springframework.http.HttpMethod.GET;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

import com.example.platform.security.Roles;
import com.example.platform.security.ShopSecurity;

/**
 * Who may call the catalog API (docs/adr/0023): browsing is public, changes are for clerks, imports for superusers.
 * Roles above a rule's role pass too (SUPERUSER &gt; MANAGER &gt; CLERK). Paths without a rule are denied.
 */
@Configuration(proxyBeanMethods = false)
class SecurityConfiguration {

	@Bean
	SecurityFilterChain catalogApi(HttpSecurity http, ShopSecurity shop) throws Exception {
		return shop.resourceServer(http, rules -> rules
				.requestMatchers(GET, "/api/products/**", "/api/categories/**").permitAll()
				.requestMatchers("/api/products/**", "/api/categories/**").hasRole(Roles.CLERK)
				.requestMatchers("/api/imports/**").hasRole(Roles.SUPERUSER));
	}
}
