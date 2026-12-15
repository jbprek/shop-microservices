package com.example.shop.inventory.adapter.in.web;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

import com.example.platform.security.Roles;
import com.example.platform.security.ShopSecurity;

/**
 * Who may call the inventory API (docs/adr/0023): stock is for clerks, imports for superusers. Roles above a rule's
 * role pass too (SUPERUSER &gt; MANAGER &gt; CLERK). Paths without a rule are denied.
 */
@Configuration(proxyBeanMethods = false)
class SecurityConfiguration {

	@Bean
	SecurityFilterChain inventoryApi(HttpSecurity http, ShopSecurity shop) throws Exception {
		return shop.resourceServer(http, rules -> rules
				.requestMatchers("/api/inventory/**").hasRole(Roles.CLERK)
				.requestMatchers("/api/imports/**").hasRole(Roles.SUPERUSER));
	}
}
