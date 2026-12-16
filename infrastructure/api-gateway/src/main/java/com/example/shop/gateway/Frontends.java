package com.example.shop.gateway;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * The web apps the gateway serves, by host name (docs/adr/0026): {@code GATEWAY_FRONTENDS}, a comma-separated list
 * of {@code host=url}, e.g. {@code shop.localhost=http://shop-web-react:8080}. A request whose {@code Host} (without
 * port) is one of them, and whose path is not the API's, goes to that app. Empty: the gateway serves no web apps.
 */
@Component
class Frontends {

	private final Map<String, URI> byHost;

	Frontends(@Value("${shop.frontends:}") String setting) {
		this.byHost = parse(setting);
	}

	static Map<String, URI> parse(String setting) {
		var byHost = new LinkedHashMap<String, URI>();
		if (!StringUtils.hasText(setting)) {
			return byHost;
		}
		for (var entry : setting.split(",")) {
			var parts = entry.trim().split("=", 2);
			if (parts.length != 2 || !StringUtils.hasText(parts[0]) || !parts[1].trim().matches("https?://\\S+")) {
				throw new IllegalArgumentException(
						"GATEWAY_FRONTENDS: expected host=http(s)://url, comma-separated, got '%s'".formatted(entry.trim()));
			}
			var host = parts[0].trim().toLowerCase(Locale.ROOT);
			if (host.contains(":") || host.contains("/")) {
				throw new IllegalArgumentException("GATEWAY_FRONTENDS: '%s' must be a host name without port or path"
						.formatted(parts[0].trim()));
			}
			byHost.put(host, URI.create(parts[1].trim()));
		}
		return byHost;
	}

	/** Host name (lower case, no port) → the app's server. */
	Map<String, URI> byHost() {
		return byHost;
	}

	boolean serves(String hostName) {
		return hostName != null && byHost.containsKey(hostName.toLowerCase(Locale.ROOT));
	}

	/** Paths that belong to the API on every host, including the web apps' hosts. */
	static boolean isApiPath(String path) {
		return path.startsWith("/api/") || path.equals("/api") || path.matches("/[^/]+/v3/api-docs");
	}
}
