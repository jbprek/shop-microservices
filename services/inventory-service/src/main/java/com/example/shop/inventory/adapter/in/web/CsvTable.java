package com.example.shop.inventory.adapter.in.web;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import tools.jackson.core.JacksonException;
import tools.jackson.dataformat.csv.CsvMapper;
import tools.jackson.dataformat.csv.CsvSchema;

/**
 * Reads a CSV document with a header row (RFC 4180: comma-separated, fields with commas, quotes or line breaks in
 * double quotes). Column names are matched case-insensitively; unknown columns are ignored, so files may carry extra
 * columns for their own use.
 */
final class CsvTable {

	private static final CsvMapper MAPPER = CsvMapper.shared();

	private CsvTable() {}

	/**
	 * @return one map per data row, keyed by lower-case column name; blank lines are skipped
	 * @throws IllegalArgumentException if the document cannot be parsed or a required column is missing
	 */
	static List<Map<String, String>> read(String csv, Set<String> requiredColumns) {

		var rows = new ArrayList<Map<String, String>>();

		if (csv == null || csv.isBlank()) {
			return rows;
		}

		try (var values = MAPPER.readerForMapOf(String.class).with(CsvSchema.emptySchema().withHeader())
				.<Map<String, String>> readValues(csv.strip())) {

			while (values.hasNextValue()) {

				var row = new LinkedHashMap<String, String>();
				values.nextValue().forEach((column, value) -> row.put(column.strip().toLowerCase(Locale.ROOT), value));

				if (rows.isEmpty()) {
					requireColumns(row.keySet(), requiredColumns);
				}

				if (row.values().stream().anyMatch(value -> value != null && !value.isBlank())) {
					rows.add(row);
				}
			}
		} catch (JacksonException ex) {
			throw new IllegalArgumentException("Unreadable CSV: " + ex.getOriginalMessage());
		}

		return rows;
	}

	private static void requireColumns(Set<String> columns, Set<String> required) {

		var missing = required.stream().filter(column -> !columns.contains(column)).sorted().toList();

		if (!missing.isEmpty()) {
			throw new IllegalArgumentException("Missing CSV column(s): " + String.join(", ", missing));
		}
	}
}
