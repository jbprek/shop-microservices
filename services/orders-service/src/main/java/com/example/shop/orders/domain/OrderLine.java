package com.example.shop.orders.domain;

import java.util.Objects;

import org.jmolecules.ddd.types.Entity;

import com.example.platform.kernel.Money;

/**
 * Entity inside the {@link Order} aggregate. Has identity, but is only reachable via its order.
 */
public class OrderLine implements Entity<Order, OrderLineId> {

	private final OrderLineId id;
	private final ProductRef product;
	private final String productName;
	private final Quantity quantity;
	private final Money unitPrice;

	private OrderLine(OrderLineId id, ProductRef product, String productName, Quantity quantity, Money unitPrice) {

		this.id = Objects.requireNonNull(id);
		this.product = Objects.requireNonNull(product);
		this.productName = Objects.requireNonNull(productName);
		this.quantity = Objects.requireNonNull(quantity);
		this.unitPrice = Objects.requireNonNull(unitPrice);
	}

	static OrderLine of(PricedItem item) {
		return new OrderLine(OrderLineId.newId(), item.product(), item.productName(), item.quantity(), item.unitPrice());
	}

	public static OrderLine restore(OrderLineId id, ProductRef product, String productName, Quantity quantity,
			Money unitPrice) {
		return new OrderLine(id, product, productName, quantity, unitPrice);
	}

	public Money lineTotal() {
		return unitPrice.times(quantity.value());
	}

	@Override
	public OrderLineId getId() {
		return id;
	}

	public ProductRef product() {
		return product;
	}

	public String productName() {
		return productName;
	}

	public Quantity quantity() {
		return quantity;
	}

	public Money unitPrice() {
		return unitPrice;
	}
}
