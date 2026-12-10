package com.example.shop.orders.domain;

import java.util.Objects;

import org.jmolecules.ddd.types.ValueObject;

import com.example.platform.kernel.Money;

/**
 * Input to {@link Order#place}: a product with its quantity and the price captured from the catalog.
 */
public record PricedItem(ProductRef product, String productName, Quantity quantity, Money unitPrice)
		implements ValueObject {

	public PricedItem {
		Objects.requireNonNull(product);
		Objects.requireNonNull(productName);
		Objects.requireNonNull(quantity);
		Objects.requireNonNull(unitPrice);
	}

	/**
	 * Combines two items for the same product into one by adding up the quantities.
	 */
	PricedItem combine(PricedItem other) {

		if (!product.equals(other.product)) {
			throw new IllegalArgumentException("Cannot combine items of different products");
		}

		if (!unitPrice.equals(other.unitPrice)) {
			throw new OrderException("Product %s was priced inconsistently".formatted(product.id()));
		}

		return new PricedItem(product, productName, quantity.plus(other.quantity), unitPrice);
	}
}
