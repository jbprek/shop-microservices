package com.example.platform.security;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type;
import org.springframework.context.annotation.Bean;
import org.springframework.security.access.hierarchicalroles.RoleHierarchy;
import org.springframework.security.access.hierarchicalroles.RoleHierarchyImpl;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;

/**
 * Beans for {@link ShopSecurity}: the Keycloak role mapping, the role hierarchy and the problem-detail errors.
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = Type.SERVLET)
public class ShopSecurityAutoConfiguration {

	/** SUPERUSER &gt; MANAGER &gt; CLERK, and SUPERUSER &gt; USER. Used by URL rules and {@link ShopSecurity#hasRole}. */
	@Bean
	@ConditionalOnMissingBean
	static RoleHierarchy roleHierarchy() {
		return RoleHierarchyImpl.withDefaultRolePrefix()
				.role(Roles.SUPERUSER).implies(Roles.MANAGER, Roles.USER)
				.role(Roles.MANAGER).implies(Roles.CLERK)
				.build();
	}

	@Bean
	@ConditionalOnMissingBean
	JwtAuthenticationConverter jwtAuthenticationConverter() {

		var converter = new JwtAuthenticationConverter();
		converter.setJwtGrantedAuthoritiesConverter(new KeycloakRolesConverter());

		return converter;
	}

	@Bean
	@ConditionalOnMissingBean
	ProblemDetailSecurityErrors problemDetailSecurityErrors() {
		return new ProblemDetailSecurityErrors();
	}

	@Bean
	@ConditionalOnMissingBean
	ShopSecurity shopSecurity(JwtAuthenticationConverter jwtAuthenticationConverter,
			ProblemDetailSecurityErrors problemDetailSecurityErrors, RoleHierarchy roleHierarchy) {
		return new ShopSecurity(jwtAuthenticationConverter, problemDetailSecurityErrors, roleHierarchy);
	}
}
