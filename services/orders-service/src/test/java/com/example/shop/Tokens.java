package com.example.shop;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import java.util.List;
import java.util.Map;

import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.example.platform.security.KeycloakRolesConverter;

/**
 * Signed-in callers for MockMvc. The token carries the realm role the way Keycloak issues it, and the real
 * {@link KeycloakRolesConverter} maps it, so the tests check the same mapping as production (docs/adr/0023).
 */
final class Tokens {

	static RequestPostProcessor customer(String subject) {
		return as(subject, "user");
	}

	static RequestPostProcessor clerk() {
		return as("clara", "clerk");
	}

	static RequestPostProcessor manager() {
		return as("mike", "manager");
	}

	static RequestPostProcessor superuser() {
		return as("sam", "superuser");
	}

	static RequestPostProcessor as(String subject, String realmRole) {
		return jwt().jwt(token -> token.subject(subject).claim("preferred_username", subject).claim("realm_access", Map.of("roles", List.of(realmRole))))
				.authorities(new KeycloakRolesConverter());
	}

	private Tokens() {}
}
