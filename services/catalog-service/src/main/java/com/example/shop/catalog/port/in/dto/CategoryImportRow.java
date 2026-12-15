package com.example.shop.catalog.port.in.dto;

/**
 * One row of a category import.
 *
 * @param row the 1-based data row, for the report
 * @param path the category path from the root, e.g. {@code Hardware > Peripherals > Mouse}
 */
public record CategoryImportRow(int row, String path) {}
