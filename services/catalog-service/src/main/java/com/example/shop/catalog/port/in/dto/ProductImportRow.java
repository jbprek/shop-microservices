package com.example.shop.catalog.port.in.dto;

/**
 * One row of a product import, as read from the file: values are parsed and validated by the use case, so that a bad
 * value fails its row and not the whole file.
 *
 * @param row the 1-based data row, for the report
 * @param category the leaf category path, e.g. {@code Hardware > Peripherals > Mouse}
 * @param status {@code ACTIVE} (default when blank) or {@code DISCONTINUED}
 */
public record ProductImportRow(int row, String sku, String name, String price, String currency, String category,
		String imageUrl, String description, String status) {}
