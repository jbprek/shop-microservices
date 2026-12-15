package com.example.shop.inventory.application;

import java.util.Locale;

/**
 * SKUs are compared like the catalog does (its {@code Sku} value object): without surrounding blanks, in upper case.
 */
final class Skus {

	private Skus() {}

	static String normalize(String sku) {
		return sku == null || sku.isBlank() ? null : sku.strip().toUpperCase(Locale.ROOT);
	}
}
