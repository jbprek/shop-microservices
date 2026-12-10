package com.example.shop.orders.application;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.shop.orders.domain.CustomerId;
import com.example.shop.orders.domain.Order;
import com.example.shop.orders.domain.OrderException;
import com.example.shop.orders.domain.OrderId;
import com.example.shop.orders.domain.OrderLine;
import com.example.shop.orders.domain.OrderNotFoundException;
import com.example.shop.orders.domain.PricedItem;
import com.example.shop.orders.domain.ProductRef;
import com.example.shop.orders.domain.Quantity;
import com.example.shop.orders.port.in.OrderFulfillment;
import com.example.shop.orders.port.in.OrderManagement;
import com.example.shop.orders.port.in.OrderView;
import com.example.shop.orders.port.in.PlaceOrderCommand;
import com.example.shop.orders.port.out.Orders;
import com.example.shop.orders.port.out.ProductReplicas;

/**
 * Order use cases (driven by REST) and the orders side of the reservation saga (driven by inventory events).
 */
@Service
@Transactional
class OrderService implements OrderManagement, OrderFulfillment {

	private static final Logger log = LoggerFactory.getLogger(OrderService.class);

	private final Orders orders;
	private final ProductReplicas products;
	private final ApplicationEventPublisher events;
	private final Clock clock;

	OrderService(Orders orders, ProductReplicas products, ApplicationEventPublisher events, Clock clock) {
		this.orders = orders;
		this.products = products;
		this.events = events;
		this.clock = clock;
	}

	// --- OrderManagement ---

	@Override
	public OrderView place(PlaceOrderCommand command) {

		var items = command.items().stream().map(this::price).toList();
		var order = Order.place(new CustomerId(command.customerId()), items, clock.instant());

		return saveAndPublish(order);
	}

	@Override
	public OrderView cancel(UUID orderId, String reason) {

		var order = load(orderId);
		order.cancel(reason, clock.instant());

		return saveAndPublish(order);
	}

	@Override
	public OrderView complete(UUID orderId) {

		var order = load(orderId);
		order.complete(clock.instant());

		return saveAndPublish(order);
	}

	@Override
	@Transactional(readOnly = true)
	public OrderView get(UUID orderId) {
		return toView(load(orderId));
	}

	@Override
	@Transactional(readOnly = true)
	public List<OrderView> findByCustomer(String customerId) {
		return orders.findByCustomer(new CustomerId(customerId)).stream().map(OrderService::toView).toList();
	}

	// --- OrderFulfillment (saga replies) ---

	@Override
	public void stockReserved(UUID orderId) {

		var order = load(orderId);

		if (!order.isAwaitingStock()) {
			// E.g. the customer cancelled meanwhile – inventory releases the stock on OrderCancelled.
			log.info("Ignoring stock reservation for order {} in status {}", orderId, order.status());
			return;
		}

		order.confirm(clock.instant());
		saveAndPublish(order);
	}

	@Override
	public void stockReservationFailed(UUID orderId, String reason) {

		var order = load(orderId);

		if (!order.isAwaitingStock()) {
			log.info("Ignoring failed reservation for order {} in status {}", orderId, order.status());
			return;
		}

		order.reject(reason, clock.instant());
		saveAndPublish(order);
	}

	// --- helpers ---

	/**
	 * Prices an item from the local product replica – no remote call, so ordering keeps working while the catalog
	 * service is down. The replica is eventually consistent: a price change reaches it within moments.
	 */
	private PricedItem price(PlaceOrderCommand.Item item) {

		var product = products.findById(item.productId())
				.orElseThrow(() -> new OrderException("Unknown product " + item.productId()));

		if (!product.orderable()) {
			throw new OrderException("Product %s is not available for ordering".formatted(product.name()));
		}

		return new PricedItem(new ProductRef(product.productId()), product.name(), new Quantity(item.quantity()),
				product.price());
	}

	private Order load(UUID id) {

		var orderId = new OrderId(id);

		return orders.findById(orderId).orElseThrow(() -> new OrderNotFoundException(orderId));
	}

	/**
	 * Published inside the transaction: the Event Publication Registry stores the events atomically with the order
	 * (outbox) and externalizes them to Kafka after commit.
	 */
	private OrderView saveAndPublish(Order order) {

		orders.save(order);
		order.pullDomainEvents().forEach(events::publishEvent);

		return toView(order);
	}

	private static OrderView toView(Order order) {

		var total = order.total();

		return new OrderView(order.getId().value(), order.customer().value(), order.status().name(),
				order.lines().stream().map(OrderService::toView).toList(), total.amount(), total.currencyCode(),
				order.placedAt(), order.closedAt(), order.closingReason());
	}

	private static OrderView.Line toView(OrderLine line) {

		return new OrderView.Line(line.product().id(), line.productName(), line.quantity().value(),
				line.unitPrice().amount(), line.lineTotal().amount());
	}
}
