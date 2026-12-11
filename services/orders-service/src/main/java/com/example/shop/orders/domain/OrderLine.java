package com.example.shop.orders.domain;

import java.util.Objects;

import lombok.Getter;

import org.jmolecules.ddd.annotation.Entity;
import org.jmolecules.ddd.annotation.Identity;

import com.example.platform.kernel.Money;

/**
 * Entity inside the {@link Order} aggregate. Has identity, but is only reachable via its order.
 */
@Entity
@Getter
public class OrderLine {

	@Identity
	private final OrderLineId id;
	private final ProductRef product;
	private final String productName;
	private final Quantity quantity;
	private final Money unitPrice;

	/**
	 * Reconstitutes an order line from its persisted state, checking its invariants. Records no events: use the
	 * intention-revealing factory to create a new order line.
	 */
	public OrderLine(OrderLineId id, ProductRef product, String productName, Quantity quantity, Money unitPrice) {

		this.id = Objects.requireNonNull(id);
		this.product = Objects.requireNonNull(product);
		this.productName = Objects.requireNonNull(productName);
		this.quantity = Objects.requireNonNull(quantity);
		this.unitPrice = Objects.requireNonNull(unitPrice);
	}

	static OrderLine of(PricedItem item) {
		return new OrderLine(OrderLineId.newId(), item.product(), item.productName(), item.quantity(), item.unitPrice());
	}

	public Money lineTotal() {
		return unitPrice.times(quantity.value());
	}
}
