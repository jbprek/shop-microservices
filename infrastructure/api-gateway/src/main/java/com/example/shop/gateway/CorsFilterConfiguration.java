package com.example.shop.gateway;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

/**
 * CORS for browser clients, once for all services. Preflight requests are answered here and never reach a service;
 * requests from other origins are rejected with {@code 403}.
 */
@Configuration(proxyBeanMethods = false)
class CorsFilterConfiguration {

	@Bean
	FilterRegistrationBean<CorsFilter> corsFilter(@Value("${shop.cors.allowed-origins}") List<String> allowedOrigins) {

		var cors = new CorsConfiguration();
		cors.setAllowedOrigins(allowedOrigins);
		cors.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
		cors.setAllowedHeaders(List.of("*"));
		cors.setExposedHeaders(List.of(CorrelationIdFilter.HEADER, RateLimitFilter.REMAINING, "Location"));
		cors.setMaxAge(3600L);

		var source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/**", cors);

		var registration = new FilterRegistrationBean<>(new CorsFilter(source));
		registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 1); // right after the correlation id

		return registration;
	}
}
