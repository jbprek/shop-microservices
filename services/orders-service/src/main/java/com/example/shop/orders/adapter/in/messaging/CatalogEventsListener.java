package com.example.shop.orders.adapter.in.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.example.platform.events.Topics;
import com.example.platform.events.catalog.ProductDiscontinued;
import com.example.platform.events.catalog.ProductPriceChanged;
import com.example.platform.events.catalog.ProductRegistered;
import com.example.shop.orders.port.in.ProductCatalogSync;

/**
 * Keeps the local product replica up to date from the catalog's topic. The payload type is resolved from the
 * message's type header, and each type is routed to its {@link KafkaHandler}.
 */
@Component
@KafkaListener(id = "orders-catalog-sync", groupId = "orders-service", topics = Topics.CATALOG_PRODUCTS)
class CatalogEventsListener {

	private static final Logger log = LoggerFactory.getLogger(CatalogEventsListener.class);

	private final ProductCatalogSync catalog;
	private final IdempotentConsumer inbox;

	CatalogEventsListener(ProductCatalogSync catalog, IdempotentConsumer inbox) {
		this.catalog = catalog;
		this.inbox = inbox;
	}

	@KafkaHandler
	@Transactional
	public void on(ProductRegistered event) {

		if (inbox.firstDelivery(event)) {
			catalog.productRegistered(event.productId(), event.name(), event.price(), event.currency());
		}
	}

	@KafkaHandler
	@Transactional
	public void on(ProductPriceChanged event) {

		if (inbox.firstDelivery(event)) {
			catalog.priceChanged(event.productId(), event.price(), event.currency());
		}
	}

	@KafkaHandler
	@Transactional
	public void on(ProductDiscontinued event) {

		if (inbox.firstDelivery(event)) {
			catalog.productDiscontinued(event.productId());
		}
	}

	/**
	 * Tolerant reader: event types this service does not care about (or newer ones it does not know yet) are ignored.
	 */
	@KafkaHandler(isDefault = true)
	public void ignore(Object event) {
		log.debug("Ignoring {}", event.getClass().getSimpleName());
	}
}
