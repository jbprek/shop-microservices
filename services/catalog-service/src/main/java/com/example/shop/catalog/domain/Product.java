package com.example.shop.catalog.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.jmolecules.ddd.types.AggregateRoot;

import com.example.platform.events.IntegrationEvent;
import com.example.platform.events.catalog.ProductDiscontinued;
import com.example.platform.events.catalog.ProductPriceChanged;
import com.example.platform.events.catalog.ProductRegistered;
import com.example.platform.kernel.DomainException;
import com.example.platform.kernel.Money;

/**
 * Aggregate root for a sellable product.
 * <p>
 * Invariants:
 * <ul>
 * <li>A product always has a SKU, a non-blank name (max. 200 chars) and a price.</li>
 * <li>A discontinued product cannot be repriced.</li>
 * <li>Discontinuing is irreversible and idempotent.</li>
 * </ul>
 * Every state change other services care about records an integration event carrying the new state, so that
 * consumers (orders' product replica, inventory) never need to call back.
 */
public class Product implements AggregateRoot<Product, ProductId> {

	private final ProductId id;
	private final Sku sku;
	private final String name;
	private Money price;
	private ProductStatus status;

	private final List<IntegrationEvent> domainEvents = new ArrayList<>();

	/**
	 * Reconstitutes a product from its persisted state, checking its invariants. Records no events: use the
	 * intention-revealing factory to create a new product.
	 */
	public Product(ProductId id, Sku sku, String name, Money price, ProductStatus status) {

		this.id = Objects.requireNonNull(id, "Id must not be null");
		this.sku = Objects.requireNonNull(sku, "SKU must not be null");
		this.name = validName(name);
		this.price = Objects.requireNonNull(price, "Price must not be null");
		this.status = Objects.requireNonNull(status, "Status must not be null");
	}

	public static Product register(Sku sku, String name, Money price, Instant now) {

		var product = new Product(ProductId.newId(), sku, name, price, ProductStatus.ACTIVE);
		product.domainEvents.add(ProductRegistered.of(product.id.value(), sku.value(), product.name, price.amount(),
				price.currencyCode(), now));

		return product;
	}

	public void changePrice(Money newPrice, Instant now) {

		Objects.requireNonNull(newPrice, "Price must not be null");

		if (!isAvailable()) {
			throw new DomainException("Cannot change the price of discontinued product " + sku);
		}

		if (newPrice.equals(price)) {
			return;
		}

		this.price = newPrice;
		domainEvents.add(ProductPriceChanged.of(id.value(), newPrice.amount(), newPrice.currencyCode(), now));
	}

	public void discontinue(Instant now) {

		if (!isAvailable()) {
			return;
		}

		this.status = ProductStatus.DISCONTINUED;
		domainEvents.add(ProductDiscontinued.of(id.value(), now));
	}

	public boolean isAvailable() {
		return status == ProductStatus.ACTIVE;
	}

	@Override
	public ProductId getId() {
		return id;
	}

	public Sku getSku() {
		return sku;
	}

	public String getName() {
		return name;
	}

	public Money getPrice() {
		return price;
	}

	public ProductStatus getStatus() {
		return status;
	}

	public List<IntegrationEvent> pullDomainEvents() {

		var events = List.copyOf(domainEvents);
		domainEvents.clear();

		return events;
	}

	private static String validName(String name) {

		if (name == null || name.isBlank()) {
			throw new IllegalArgumentException("Product name must not be blank");
		}

		if (name.length() > 200) {
			throw new IllegalArgumentException("Product name must not exceed 200 characters");
		}

		return name.strip();
	}
}
