package com.example.shop.catalog.domain;

import java.net.URI;
import java.net.URISyntaxException;

import org.jmolecules.ddd.annotation.ValueObject;

/**
 * Absolute {@code http} or {@code https} URL of a product image, at most 2048 characters.
 */
@ValueObject
public record ImageUrl(String value) {

	public ImageUrl {

		if (value == null || value.isBlank()) {
			throw new IllegalArgumentException("Image URL must not be blank");
		}

		value = value.strip();

		if (value.length() > 2048) {
			throw new IllegalArgumentException("Image URL must not exceed 2048 characters");
		}

		try {
			var uri = new URI(value);
			var scheme = uri.getScheme();

			if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))
					|| uri.getHost() == null) {
				throw new IllegalArgumentException("Image URL must be an absolute http(s) URL: " + value);
			}
		} catch (URISyntaxException ex) {
			throw new IllegalArgumentException("Invalid image URL: " + value, ex);
		}
	}

	@Override
	public String toString() {
		return value;
	}
}
