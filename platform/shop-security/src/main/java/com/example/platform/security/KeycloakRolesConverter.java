package com.example.platform.security;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Maps the realm roles of a Keycloak token ({@code "realm_access": {"roles": [...]}}) to {@code ROLE_<NAME>}
 * authorities. Only the shop's {@link Roles} are mapped; Keycloak's own (e.g. {@code offline_access}) are ignored.
 */
public class KeycloakRolesConverter implements Converter<Jwt, Collection<GrantedAuthority>> {

	static final String REALM_ACCESS = "realm_access";

	@Override
	public Collection<GrantedAuthority> convert(Jwt jwt) {

		if (!(jwt.getClaims().get(REALM_ACCESS) instanceof Map<?, ?> realmAccess)
				|| !(realmAccess.get("roles") instanceof Collection<?> roles)) {
			return List.of();
		}

		return roles.stream()
				.map(role -> String.valueOf(role).toUpperCase(Locale.ROOT))
				.filter(Roles.ALL::contains)
				.<GrantedAuthority> map(role -> new SimpleGrantedAuthority("ROLE_" + role))
				.toList();
	}
}
