package com.example.shop.catalog.application;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.platform.kernel.Money;
import com.example.shop.catalog.domain.DuplicateSkuException;
import com.example.shop.catalog.domain.Product;
import com.example.shop.catalog.domain.ProductId;
import com.example.shop.catalog.domain.ProductNotFoundException;
import com.example.shop.catalog.domain.Sku;
import com.example.shop.catalog.port.in.ChangePriceCommand;
import com.example.shop.catalog.port.in.ProductManagement;
import com.example.shop.catalog.port.in.ProductView;
import com.example.shop.catalog.port.in.RegisterProductCommand;
import com.example.shop.catalog.port.out.Products;

@Service
@Transactional
class ProductCatalogService implements ProductManagement {

	private final Products products;
	private final ApplicationEventPublisher events;
	private final Clock clock;

	ProductCatalogService(Products products, ApplicationEventPublisher events, Clock clock) {
		this.products = products;
		this.events = events;
		this.clock = clock;
	}

	@Override
	public ProductView register(RegisterProductCommand command) {

		var sku = new Sku(command.sku());

		if (products.existsBySku(sku)) {
			throw new DuplicateSkuException(sku);
		}

		var product = Product.register(sku, command.name(), Money.of(command.price(), command.currency()),
				clock.instant());

		return saveAndPublish(product);
	}

	@Override
	public ProductView changePrice(ChangePriceCommand command) {

		var product = load(command.productId());
		product.changePrice(Money.of(command.price(), command.currency()), clock.instant());

		return saveAndPublish(product);
	}

	@Override
	public ProductView discontinue(UUID productId) {

		var product = load(productId);
		product.discontinue(clock.instant());

		return saveAndPublish(product);
	}

	@Override
	@Transactional(readOnly = true)
	public ProductView get(UUID productId) {
		return toView(load(productId));
	}

	@Override
	@Transactional(readOnly = true)
	public List<ProductView> findAll() {
		return products.findAll().stream().map(ProductCatalogService::toView).toList();
	}

	private Product load(UUID id) {

		var productId = new ProductId(id);

		return products.findById(productId).orElseThrow(() -> new ProductNotFoundException(productId));
	}

	/**
	 * Events are published inside the transaction. Spring Modulith's Event Publication Registry stores them in the
	 * same database transaction (outbox) and, after commit, externalizes them to Kafka. If Kafka is down, the
	 * publication stays incomplete and is retried – the product change and its event can never diverge.
	 */
	private ProductView saveAndPublish(Product product) {

		products.save(product);
		product.pullDomainEvents().forEach(events::publishEvent);

		return toView(product);
	}

	private static ProductView toView(Product product) {

		return new ProductView(product.getId().value(), product.sku().value(), product.name(),
				product.price().amount(), product.price().currencyCode(), product.status().name());
	}
}
