package com.example.shop.inventory.port.in.dto;

/**
 * A problem with one row of an import.
 *
 * @param row the 1-based data row (the header row not counted)
 * @param key what the row is about, here the SKU
 * @param severity {@code ERROR}: the row was rejected; {@code PENDING}: the SKU is not tracked yet, because inventory
 *        has not received the product's {@code ProductRegistered} event; importing the row again later applies it
 */
public record ImportIssue(int row, String key, Severity severity, String message) {

	public enum Severity {
		ERROR, PENDING
	}
}
