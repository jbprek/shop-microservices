package com.example.shop.inventory.adapter.in.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.example.platform.events.Topics;
import com.example.platform.events.orders.OrderCancelled;
import com.example.platform.events.orders.OrderPlaced;
import com.example.platform.events.orders.OrderedItem;
import com.example.shop.inventory.port.in.InventoryManagement;
import com.example.shop.inventory.port.in.dto.StockRequest;

/**
 * Inventory's side of the reservation saga: reserves on {@link OrderPlaced}, releases on {@link OrderCancelled}.
 * Events of one order arrive in order (message key = order id), so a cancellation is never processed before the
 * placement it refers to.
 */
@Component
@KafkaListener(id = "inventory-order-events", groupId = "inventory-service", topics = Topics.ORDERS)
class OrderEventsListener {

	private static final Logger log = LoggerFactory.getLogger(OrderEventsListener.class);

	private final InventoryManagement inventory;
	private final IdempotentConsumer inbox;

	OrderEventsListener(InventoryManagement inventory, IdempotentConsumer inbox) {
		this.inventory = inventory;
		this.inbox = inbox;
	}

	@KafkaHandler
	@Transactional
	public void on(OrderPlaced event) {

		if (inbox.firstDelivery(event)) {

			var requests = event.items().stream()
					.map(it -> new StockRequest(it.productId(), it.quantity()))
					.toList();

			inventory.reserve(event.orderId(), requests);
		}
	}

	@KafkaHandler
	@Transactional
	public void on(OrderCancelled event) {

		if (inbox.firstDelivery(event)) {
			inventory.release(event.orderId(), event.items().stream().map(OrderedItem::productId).toList());
		}
	}

	/**
	 * OrderConfirmed, OrderRejected, OrderCompleted and future event types need no reaction from inventory.
	 */
	@KafkaHandler(isDefault = true)
	public void ignore(Object event) {
		log.debug("Ignoring {}", event.getClass().getSimpleName());
	}
}
