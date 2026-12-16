package com.example.shop.orders.port.in.dto;

/**
 * Filter of the order search for staff. Every criterion is optional.
 *
 * @param status one of the order statuses ({@code PLACED}, {@code CONFIRMED}, …); {@code null}: any
 * @param customer part of the customer's name, case-insensitive; {@code null}: any customer
 */
public record OrderSearch(String status, String customer) {

	public OrderSearch {
		status = status == null || status.isBlank() ? null : status.strip();
		customer = customer == null || customer.isBlank() ? null : customer.strip();
	}
}
