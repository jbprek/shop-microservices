package com.example.platform.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The shared setup in a running web app: public paths, 401/403, the hierarchy in URL rules, deny by default.
 */
@SpringBootTest(properties = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:1/never-called")
@AutoConfigureMockMvc
class ShopSecurityWebTests {

	@Autowired MockMvcTester mvc;

	@Test
	void publicPathsNeedNoToken() {
		assertThat(mvc.get().uri("/things")).hasStatusOk();
	}

	@Test
	void aProtectedPathWithoutTokenIs401() {
		assertThat(mvc.post().uri("/things")).hasStatus(401).headers().containsHeader("WWW-Authenticate");
	}

	@Test
	void aRoleBelowTheRuleIs403() {
		assertThat(mvc.post().uri("/things").with(as("user"))).hasStatus(403)
				.bodyJson().extractingPath("$.title").isEqualTo("Access denied");
	}

	@Test
	void theRuleRoleAndRolesAboveItPass() {

		assertThat(mvc.post().uri("/things").with(as("clerk"))).hasStatusOk();
		assertThat(mvc.post().uri("/things").with(as("superuser"))).hasStatusOk();
	}

	@Test
	void aPathWithoutRuleIsDenied() {
		assertThat(mvc.get().uri("/unlisted").with(as("superuser"))).hasStatus(403);
	}

	@Test
	void codeCanCheckRolesThroughTheHierarchy() {
		assertThat(mvc.get().uri("/whoami").with(as("superuser"))).hasStatusOk().bodyText().isEqualTo("alice manager");
	}

	static RequestPostProcessor as(String role) {
		return jwt().jwt(token -> token.subject("alice").claim("realm_access", Map.of("roles", List.of(role))))
				.authorities(new KeycloakRolesConverter());
	}

	@SpringBootApplication
	static class TestApp {

		@Bean
		SecurityFilterChain api(HttpSecurity http, ShopSecurity shop) throws Exception {
			return shop.resourceServer(http, rules -> rules
					.requestMatchers(HttpMethod.GET, "/things").permitAll()
					.requestMatchers("/things").hasRole(Roles.CLERK)
					.requestMatchers("/whoami").authenticated());
		}

		@RestController
		static class Things {

			private final ShopSecurity shop;

			Things(ShopSecurity shop) {
				this.shop = shop;
			}

			@GetMapping({ "/things", "/unlisted" })
			String list() {
				return "[]";
			}

			@PostMapping("/things")
			String create() {
				return "{}";
			}

			@GetMapping("/whoami")
			String whoami(Authentication authentication) {
				return authentication.getName() + (shop.hasRole(authentication, Roles.MANAGER) ? " manager" : "");
			}
		}
	}
}
