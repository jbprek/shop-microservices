package com.example.shop.catalog.port.in.dto;

/**
 * A problem with one row of an import.
 *
 * @param row the 1-based data row (the header row not counted)
 * @param key what the row is about, e.g. the SKU or the category path
 * @param severity {@code ERROR}: the row was not applied; {@code WARNING}: the row was applied (or was unchanged) but
 *        some of its values were ignored
 */
public record ImportIssue(int row, String key, Severity severity, String message) {

	public enum Severity {
		ERROR, WARNING
	}
}
