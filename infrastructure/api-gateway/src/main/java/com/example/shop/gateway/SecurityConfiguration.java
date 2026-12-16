package com.example.shop.gateway;

import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.HEAD;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

import com.example.platform.security.ShopSecurity;

/**
 * Authentication at the edge (docs/adr/0023): every API call needs a valid token, except browsing the catalog and
 * the API docs. Roles are checked by the services, which receive the same token (the {@code Authorization} header
 * is forwarded) and are protected on their own when called directly. The web apps' files on their hosts
 * ({@link Frontends}, docs/adr/0026) are public: the apps sign in themselves.
 */
@Configuration(proxyBeanMethods = false)
class SecurityConfiguration {

	@Bean
	SecurityFilterChain gateway(HttpSecurity http, ShopSecurity shop, Frontends frontends) throws Exception {
		return shop.resourceServer(http, rules -> rules
				.requestMatchers(GET, "/api/products/**", "/api/categories/**").permitAll()
				// The services' OpenAPI documents, routed by GatewayRoutes for the gateway's Swagger UI
				.requestMatchers(GET, "/*/v3/api-docs").permitAll()
				.requestMatchers("/api/**").authenticated()
				// After the API rules, so API paths on a web app's host are still protected
				.requestMatchers(request -> (GET.matches(request.getMethod()) || HEAD.matches(request.getMethod()))
						&& frontends.serves(request.getServerName())).permitAll());
	}
}
