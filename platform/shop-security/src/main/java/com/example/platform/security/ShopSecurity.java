package com.example.platform.security;

import org.springframework.security.access.hierarchicalroles.RoleHierarchy;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * The setup every app shares (docs/adr/0023): a stateless OAuth2 resource server that takes Keycloak JWTs, answers
 * 401/403 with problem details and leaves health, info and the API docs public. An app only adds its own path rules;
 * a request matching no rule is denied.
 *
 * <pre>{@code
 * @Bean
 * SecurityFilterChain api(HttpSecurity http, ShopSecurity shop) {
 *     return shop.resourceServer(http, rules -> rules
 *             .requestMatchers(HttpMethod.GET, "/api/products/**").permitAll()
 *             .requestMatchers("/api/products/**").hasRole(Roles.CLERK));
 * }
 * }</pre>
 */
public class ShopSecurity {

	/** Public everywhere; {@code /error} so a 404 or 500 is not turned into a 401. */
	public static final String[] PUBLIC_PATHS = { "/actuator/health/**", "/actuator/info", "/v3/api-docs/**",
			"/swagger-ui/**", "/swagger-ui.html", "/error" };

	private final JwtAuthenticationConverter authenticationConverter;
	private final ProblemDetailSecurityErrors errors;
	private final RoleHierarchy roleHierarchy;

	public ShopSecurity(JwtAuthenticationConverter authenticationConverter, ProblemDetailSecurityErrors errors,
			RoleHierarchy roleHierarchy) {
		this.authenticationConverter = authenticationConverter;
		this.errors = errors;
		this.roleHierarchy = roleHierarchy;
	}

	public SecurityFilterChain resourceServer(HttpSecurity http,
			Customizer<AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry> rules)
			throws Exception {

		return http
				// Bearer tokens only: no cookies, so no CSRF and no session
				.csrf(csrf -> csrf.disable())
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.requestCache(cache -> cache.disable())
				.oauth2ResourceServer(server -> server
						.jwt(jwt -> jwt.jwtAuthenticationConverter(authenticationConverter))
						.authenticationEntryPoint(errors)
						.accessDeniedHandler(errors))
				.exceptionHandling(handling -> handling.authenticationEntryPoint(errors).accessDeniedHandler(errors))
				.authorizeHttpRequests(authorize -> {
					authorize.requestMatchers(PUBLIC_PATHS).permitAll();
					rules.customize(authorize);
					authorize.anyRequest().denyAll();
				})
				.build();
	}

	/**
	 * Whether the caller has the role, directly or through the hierarchy, e.g. a SUPERUSER has MANAGER. For checks
	 * in code, such as "a manager sees every order, a customer only their own".
	 */
	public boolean hasRole(Authentication authentication, String role) {

		return authentication != null && roleHierarchy
				.getReachableGrantedAuthorities(authentication.getAuthorities()).stream()
				.anyMatch(authority -> ("ROLE_" + role).equals(authority.getAuthority()));
	}
}
