package com.example.shop.inventory.port.in.dto;

/**
 * One row of a stock import, as read from the file: the use case parses the values, so that a bad value fails its row
 * and not the whole file.
 *
 * @param row the 1-based data row, for the report
 * @param onHand the counted stock on hand (absolute, not a delta)
 */
public record StockImportRow(int row, String sku, String onHand) {}
