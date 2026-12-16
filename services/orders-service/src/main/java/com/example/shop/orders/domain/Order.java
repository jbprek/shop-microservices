package com.example.shop.orders.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import lombok.AccessLevel;
import lombok.Getter;

import org.jmolecules.ddd.annotation.AggregateRoot;
import org.jmolecules.ddd.annotation.Identity;

import com.example.platform.events.IntegrationEvent;
import com.example.platform.events.orders.OrderCancelled;
import com.example.platform.events.orders.OrderCompleted;
import com.example.platform.events.orders.OrderConfirmed;
import com.example.platform.events.orders.OrderPlaced;
import com.example.platform.events.orders.OrderRejected;
import com.example.platform.events.orders.OrderedItem;
import com.example.platform.kernel.Money;

/**
 * Aggregate root for a customer order.
 * <p>
 * Invariants:
 * <ul>
 * <li>1 to {@value #MAX_LINES} lines, each product at most once, all in one currency.</li>
 * <li>Captured prices never change; the total is the sum of the line totals.</li>
 * <li>Lifecycle (driven partly by the stock-reservation saga):
 *
 * <pre>
 * PLACED ──stock reserved──► CONFIRMED ──complete──► COMPLETED
 *   │  └──stock missing───► REJECTED
 *   └──────────cancel──────► CANCELLED ◄──cancel── CONFIRMED
 * </pre>
 *
 * </li>
 * </ul>
 */
@AggregateRoot
@Getter
public class Order {

	public static final int MAX_LINES = 50;

	private static final Set<OrderStatus> CANCELLABLE = Set.of(OrderStatus.PLACED, OrderStatus.CONFIRMED);

	@Identity
	private final OrderId id;
	private final CustomerId customer;
	/** The customer's name when the order was placed, for people reading orders; {@code null} on old orders. */
	private final String customerName;
	private final List<OrderLine> lines;
	private final Instant placedAt;
	private OrderStatus status;
	/** Why the order was rejected or cancelled; {@code null} otherwise. */
	private String closingReason;
	private Instant closedAt;

	@Getter(AccessLevel.NONE) // exposed only through pullDomainEvents()
	private final List<IntegrationEvent> domainEvents = new ArrayList<>();

	/**
	 * Reconstitutes an order from its persisted state, checking its invariants. Records no events: use the
	 * intention-revealing factory to create a new order.
	 */
	public Order(OrderId id, CustomerId customer, String customerName, List<OrderLine> lines, Instant placedAt,
			OrderStatus status, String closingReason, Instant closedAt) {

		this.id = Objects.requireNonNull(id, "Order id must not be null");
		this.customer = Objects.requireNonNull(customer, "Customer must not be null");
		this.customerName = customerName == null || customerName.isBlank() ? null : customerName.strip();
		this.placedAt = Objects.requireNonNull(placedAt, "Placement time must not be null");
		this.status = Objects.requireNonNull(status, "Status must not be null");
		this.closingReason = closingReason;
		this.closedAt = closedAt;

		Objects.requireNonNull(lines, "Lines must not be null");

		if (lines.isEmpty()) {
			throw new OrderException("An order must contain at least one line");
		}

		if (lines.size() > MAX_LINES) {
			throw new OrderException("An order must not contain more than %d lines".formatted(MAX_LINES));
		}

		if (lines.stream().map(it -> it.getUnitPrice().currency()).distinct().count() > 1) {
			throw new OrderException("All lines of an order must be priced in the same currency");
		}

		this.lines = List.copyOf(lines);
	}

	public static Order place(CustomerId customer, String customerName, List<PricedItem> items, Instant now) {

		Objects.requireNonNull(items, "Items must not be null");

		var byProduct = new LinkedHashMap<ProductRef, PricedItem>();
		items.forEach(item -> byProduct.merge(item.product(), item, PricedItem::combine));

		var lines = byProduct.values().stream().map(OrderLine::of).toList();
		var order = new Order(OrderId.newId(), customer, customerName, lines, now, OrderStatus.PLACED, null, null);
		var total = order.total();

		order.domainEvents.add(OrderPlaced.of(order.id.value(), customer.value(), order.orderedItems(),
				total.amount(), total.currencyCode(), now));

		return order;
	}

	/**
	 * Whether the order still waits for the outcome of the stock reservation. Used to ignore late or duplicate saga
	 * replies (e.g. stock reserved for an order the customer already cancelled).
	 */
	public boolean isAwaitingStock() {
		return status == OrderStatus.PLACED;
	}

	public void confirm(Instant now) {

		requireStatus(OrderStatus.PLACED, "confirm");

		this.status = OrderStatus.CONFIRMED;
		domainEvents.add(OrderConfirmed.of(id.value(), now));
	}

	public void reject(String reason, Instant now) {

		requireStatus(OrderStatus.PLACED, "reject");

		this.status = OrderStatus.REJECTED;
		this.closingReason = reason;
		this.closedAt = now;
		domainEvents.add(OrderRejected.of(id.value(), reason, now));
	}

	public void cancel(String reason, Instant now) {

		if (!CANCELLABLE.contains(status)) {
			throw new OrderException("Cannot cancel order %s in status %s".formatted(id, status));
		}

		this.status = OrderStatus.CANCELLED;
		this.closingReason = reason == null || reason.isBlank() ? "No reason given" : reason.strip();
		this.closedAt = Objects.requireNonNull(now);

		domainEvents.add(OrderCancelled.of(id.value(), orderedItems(), closingReason, now));
	}

	public void complete(Instant now) {

		requireStatus(OrderStatus.CONFIRMED, "complete");

		this.status = OrderStatus.COMPLETED;
		this.closedAt = Objects.requireNonNull(now);

		domainEvents.add(OrderCompleted.of(id.value(), now));
	}

	public Money total() {
		return lines.stream().map(OrderLine::lineTotal).reduce(Money::plus).orElseThrow();
	}

	public List<IntegrationEvent> pullDomainEvents() {

		var events = List.copyOf(domainEvents);
		domainEvents.clear();

		return events;
	}

	private List<OrderedItem> orderedItems() {
		return lines.stream().map(it -> new OrderedItem(it.getProduct().id(), it.getQuantity().value())).toList();
	}

	private void requireStatus(OrderStatus expected, String action) {

		if (status != expected) {
			throw new OrderException("Cannot %s order %s in status %s".formatted(action, id, status));
		}
	}
}
