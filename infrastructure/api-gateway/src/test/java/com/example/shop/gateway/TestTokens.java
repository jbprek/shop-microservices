package com.example.shop.gateway;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

/**
 * Tokens for the gateway tests, which call over real HTTP. A mocked {@link JwtDecoder} stands in for Keycloak's keys:
 * it accepts {@link #VALID} and rejects every other token.
 */
final class TestTokens {

	static final String VALID = "valid-token";
	static final String BEARER_VALID = "Bearer " + VALID;

	static void acceptOnlyTheValidToken(JwtDecoder decoder) {

		when(decoder.decode(anyString())).thenAnswer(invocation -> {
			if (!VALID.equals(invocation.getArgument(0))) {
				throw new BadJwtException("bad signature");
			}
			return Jwt.withTokenValue(VALID).header("alg", "RS256").subject("alice")
					.issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(300))
					.claim("realm_access", Map.of("roles", List.of("user"))).build();
		});
	}

	private TestTokens() {}
}
