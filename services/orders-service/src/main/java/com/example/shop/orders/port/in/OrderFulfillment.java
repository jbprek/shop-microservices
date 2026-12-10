package com.example.shop.orders.port.in;

import java.util.UUID;

/**
 * Reactions to the outcome of the stock reservation (the orders side of the reservation saga). Driven by events from
 * the inventory service. Implementations ignore outcomes for orders that are no longer waiting for stock.
 */
public interface OrderFulfillment {

	void stockReserved(UUID orderId);

	void stockReservationFailed(UUID orderId, String reason);
}
