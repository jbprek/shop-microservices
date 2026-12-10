package com.example.shop.orders.adapter.in.messaging;

import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.example.platform.events.Topics;
import com.example.platform.events.inventory.StockReservationFailed;
import com.example.platform.events.inventory.StockReserved;
import com.example.shop.orders.port.in.OrderFulfillment;

/**
 * Receives the inventory's replies in the reservation saga and confirms or rejects the order.
 */
@Component
@KafkaListener(id = "orders-reservation-outcomes", groupId = "orders-service", topics = Topics.INVENTORY_RESERVATIONS)
class InventoryEventsListener {

	private static final Logger log = LoggerFactory.getLogger(InventoryEventsListener.class);

	private final OrderFulfillment fulfillment;
	private final IdempotentConsumer inbox;

	InventoryEventsListener(OrderFulfillment fulfillment, IdempotentConsumer inbox) {
		this.fulfillment = fulfillment;
		this.inbox = inbox;
	}

	@KafkaHandler
	@Transactional
	public void on(StockReserved event) {

		if (inbox.firstDelivery(event)) {
			fulfillment.stockReserved(event.orderId());
		}
	}

	@KafkaHandler
	@Transactional
	public void on(StockReservationFailed event) {

		if (inbox.firstDelivery(event)) {
			fulfillment.stockReservationFailed(event.orderId(), describe(event));
		}
	}

	@KafkaHandler(isDefault = true)
	public void ignore(Object event) {
		log.debug("Ignoring {}", event.getClass().getSimpleName());
	}

	/**
	 * Translates the inventory's shortage details into the orders' language: a human-readable rejection reason.
	 */
	private static String describe(StockReservationFailed event) {

		return event.shortages().stream()
				.map(it -> "product %s: requested %d, available %d".formatted(it.productId(), it.requested(),
						it.available()))
				.collect(Collectors.joining("; ", "Insufficient stock (", ")"));
	}
}
