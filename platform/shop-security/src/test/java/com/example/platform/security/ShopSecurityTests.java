package com.example.platform.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

class ShopSecurityTests {

	ShopSecurityAutoConfiguration configuration = new ShopSecurityAutoConfiguration();
	ProblemDetailSecurityErrors errors = new ProblemDetailSecurityErrors();
	ShopSecurity security = new ShopSecurity(configuration.jwtAuthenticationConverter(), errors,
			ShopSecurityAutoConfiguration.roleHierarchy());

	@Test
	void mapsTheShopsRealmRolesAndIgnoresKeycloaksOwn() {

		var authorities = new KeycloakRolesConverter()
				.convert(jwt(Map.of("roles", List.of("clerk", "offline_access", "default-roles-shop"))));

		assertThat(authorities).extracting(GrantedAuthority::getAuthority).containsExactly("ROLE_CLERK");
	}

	@Test
	void aTokenWithoutRealmRolesHasNoAuthorities() {

		assertThat(new KeycloakRolesConverter().convert(jwt(null))).isEmpty();
		assertThat(new KeycloakRolesConverter().convert(jwt(Map.of("roles", "clerk")))).isEmpty();
	}

	@Test
	void theTokenSubjectIsThePrincipalName() {

		var authentication = configuration.jwtAuthenticationConverter().convert(jwt(Map.of("roles", List.of("user"))));

		assertThat(authentication.getName()).isEqualTo("alice-id");
	}

	@Test
	void rolesFollowTheHierarchy() {

		assertThat(security.hasRole(as("superuser"), Roles.CLERK)).isTrue();
		assertThat(security.hasRole(as("superuser"), Roles.USER)).isTrue();
		assertThat(security.hasRole(as("manager"), Roles.CLERK)).isTrue();
		assertThat(security.hasRole(as("manager"), Roles.USER)).isFalse();
		assertThat(security.hasRole(as("clerk"), Roles.MANAGER)).isFalse();
		assertThat(security.hasRole(as("user"), Roles.CLERK)).isFalse();
		assertThat(security.hasRole(null, Roles.USER)).isFalse();
	}

	@Test
	void unauthenticatedIsAProblemDetailWithABearerChallenge() throws Exception {

		var response = new MockHttpServletResponse();
		errors.commence(new MockHttpServletRequest("POST", "/api/products"), response,
				new InvalidBearerTokenException("bad signature"));

		assertThat(response.getStatus()).isEqualTo(401);
		assertThat(response.getContentType()).isEqualTo("application/problem+json;charset=UTF-8");
		assertThat(response.getHeader("WWW-Authenticate")).startsWith("Bearer");
		assertThat(response.getContentAsString()).contains("\"status\":401", "\"instance\":\"/api/products\"");
	}

	@Test
	void forbiddenIsAProblemDetail() throws Exception {

		var response = new MockHttpServletResponse();
		errors.handle(new MockHttpServletRequest("POST", "/api/imports/\"x\""), response,
				new AccessDeniedException("no"));

		assertThat(response.getStatus()).isEqualTo(403);
		assertThat(response.getContentAsString()).contains("\"title\":\"Access denied\"",
				"\"instance\":\"/api/imports/\\\"x\\\"\"");
	}

	private org.springframework.security.core.Authentication as(String role) {
		return configuration.jwtAuthenticationConverter().convert(jwt(Map.of("roles", List.of(role))));
	}

	private static Jwt jwt(Object realmAccess) {

		var builder = Jwt.withTokenValue("token").header("alg", "none").subject("alice-id");
		if (realmAccess != null) {
			builder.claim(KeycloakRolesConverter.REALM_ACCESS, realmAccess);
		}
		return builder.build();
	}
}
