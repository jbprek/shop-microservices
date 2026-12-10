package com.example.shop.orders.domain;

import com.example.platform.kernel.DomainException;

/**
 * A business rule of the order context was violated.
 */
public class OrderException extends DomainException {

	public OrderException(String message) {
		super(message);
	}
}
