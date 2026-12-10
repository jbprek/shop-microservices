package com.example.shop.orders.domain;

/**
 * {@code PLACED → CONFIRMED | REJECTED | CANCELLED}, {@code CONFIRMED → COMPLETED | CANCELLED}.
 * {@code REJECTED}, {@code CANCELLED} and {@code COMPLETED} are final.
 */
public enum OrderStatus {
	PLACED, CONFIRMED, REJECTED, CANCELLED, COMPLETED
}
