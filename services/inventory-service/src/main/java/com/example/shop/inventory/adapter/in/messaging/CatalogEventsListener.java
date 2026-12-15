package com.example.shop.inventory.adapter.in.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.example.platform.events.Topics;
import com.example.platform.events.catalog.ProductRegistered;
import com.example.shop.inventory.port.in.InventoryManagement;

/**
 * Starts tracking stock for every newly registered product. Other catalog events are irrelevant to inventory.
 */
@Component
@KafkaListener(id = "inventory-catalog-events", groupId = "inventory-service", topics = Topics.CATALOG_PRODUCTS)
class CatalogEventsListener {

	private static final Logger log = LoggerFactory.getLogger(CatalogEventsListener.class);

	private final InventoryManagement inventory;
	private final IdempotentConsumer inbox;

	CatalogEventsListener(InventoryManagement inventory, IdempotentConsumer inbox) {
		this.inventory = inventory;
		this.inbox = inbox;
	}

	@KafkaHandler
	@Transactional
	public void on(ProductRegistered event) {

		if (inbox.firstDelivery(event)) {
			inventory.startTracking(event.productId(), event.sku());
		}
	}

	@KafkaHandler(isDefault = true)
	public void ignore(Object event) {
		log.debug("Ignoring {}", event.getClass().getSimpleName());
	}
}
