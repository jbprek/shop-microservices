package com.example.shop.catalog.domain;

import java.util.Locale;
import java.util.regex.Pattern;

import org.jmolecules.ddd.types.ValueObject;

/**
 * Stock Keeping Unit: 3–32 characters of upper-case letters, digits and dashes. Input is normalised to upper case.
 */
public record Sku(String value) implements ValueObject {

	private static final Pattern FORMAT = Pattern.compile("[A-Z0-9-]{3,32}");

	public Sku {

		if (value == null) {
			throw new IllegalArgumentException("SKU must not be null");
		}

		value = value.strip().toUpperCase(Locale.ROOT);

		if (!FORMAT.matcher(value).matches()) {
			throw new IllegalArgumentException("Invalid SKU '%s', expected %s".formatted(value, FORMAT.pattern()));
		}
	}

	@Override
	public String toString() {
		return value;
	}
}
