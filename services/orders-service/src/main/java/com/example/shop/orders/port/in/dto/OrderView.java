package com.example.shop.orders.port.in.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Read model of an order returned by the use cases.
 */
public record OrderView(
		UUID id,
		String customerId,
		String customerName,
		String status,
		List<Line> lines,
		BigDecimal total,
		String currency,
		Instant placedAt,
		Instant closedAt,
		String closingReason) {

	public record Line(UUID productId, String productName, int quantity, BigDecimal unitPrice, BigDecimal lineTotal) {}
}
