package com.example.shop.catalog.application;

import java.time.Clock;
import java.util.Optional;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.resilience.annotation.ConcurrencyLimit;
import org.springframework.resilience.annotation.ConcurrencyLimit.ThrottlePolicy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.platform.kernel.DomainException;
import com.example.platform.kernel.Money;
import com.example.platform.kernel.Page;
import com.example.platform.kernel.PageRequest;
import com.example.shop.catalog.domain.Category;
import com.example.shop.catalog.domain.CategoryHierarchy;
import com.example.shop.catalog.domain.CategoryId;
import com.example.shop.catalog.domain.CategoryNotFoundException;
import com.example.shop.catalog.domain.DuplicateSkuException;
import com.example.shop.catalog.domain.ImageUrl;
import com.example.shop.catalog.domain.Product;
import com.example.shop.catalog.domain.ProductId;
import com.example.shop.catalog.domain.ProductNotFoundException;
import com.example.shop.catalog.domain.Sku;
import com.example.shop.catalog.port.in.dto.ChangePriceCommand;
import com.example.shop.catalog.port.in.ProductManagement;
import com.example.shop.catalog.port.in.dto.ProductSearchQuery;
import com.example.shop.catalog.port.in.dto.ProductView;
import com.example.shop.catalog.port.in.dto.RegisterProductCommand;
import com.example.shop.catalog.port.out.Categories;
import com.example.shop.catalog.port.out.Products;

@Service
@Transactional
class ProductCatalogService implements ProductManagement {

	private final Products products;
	private final Categories categories;
	private final ApplicationEventPublisher events;
	private final Clock clock;
	private final ProductViewMapper views;

	ProductCatalogService(Products products, Categories categories, ApplicationEventPublisher events, Clock clock,
			ProductViewMapper views) {
		this.products = products;
		this.categories = categories;
		this.events = events;
		this.clock = clock;
		this.views = views;
	}

	@Override
	public ProductView register(RegisterProductCommand command) {

		var sku = new Sku(command.sku());

		if (products.existsBySku(sku)) {
			throw new DuplicateSkuException(sku);
		}

		var categoryId = leafCategory(command.categoryId());
		var imageUrl = command.imageUrl() == null || command.imageUrl().isBlank() ? null
				: new ImageUrl(command.imageUrl());

		var product = Product.register(sku, command.name(), Money.of(command.price(), command.currency()),
				categoryId, imageUrl, command.description(), clock.instant());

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
	public Optional<ProductView> findBySku(String sku) {
		return products.findBySku(new Sku(sku)).map(this::toView);
	}

	/**
	 * Filters by category including every category below it, at any depth: searching {@code Peripherals} finds
	 * products categorised as {@code Mouse} under {@code Peripherals → Input devices}.
	 * <p>
	 * Bulkhead: at most {@code shop.bulkhead.product-search} searches run at once, fewer than the database connection
	 * pool, so listings can never take every connection from writes and event processing. Further calls are rejected
	 * at once (the web adapter answers 503) instead of queueing.
	 */
	@Override
	@Transactional(readOnly = true)
	@ConcurrencyLimit(limitString = "${shop.bulkhead.product-search:8}", policy = ThrottlePolicy.REJECT)
	public Page<ProductView> search(ProductSearchQuery query, PageRequest page) {

		var pageRequest = page == null ? PageRequest.first() : page;
		var hierarchy = hierarchy();

		if (query == null || query.isEmpty()) {
			return toViews(products.findAll(pageRequest), hierarchy);
		}

		var categoryId = new CategoryId(query.categoryId());

		if (hierarchy.find(categoryId).isEmpty()) {
			throw new CategoryNotFoundException(categoryId);
		}

		return toViews(products.findByCategoryIn(hierarchy.subtreeOf(categoryId), pageRequest), hierarchy);
	}

	private ProductView toView(Product product) {
		return views.toView(product, hierarchy());
	}

	private Page<ProductView> toViews(Page<Product> page, CategoryHierarchy hierarchy) {
		return page.map(product -> views.toView(product, hierarchy));
	}

	/** Loaded whole per use case: there are few categories compared to products. */
	private CategoryHierarchy hierarchy() {
		return new CategoryHierarchy(categories.findAll());
	}

	/** Products are assigned to leaf categories only, e.g. {@code Mouse} but not {@code Peripherals}. */
	private CategoryId leafCategory(UUID id) {

		if (id == null) {
			throw new IllegalArgumentException("Category must not be null");
		}

		var category = loadCategory(id);

		if (categories.hasChildren(category.getId())) {
			throw new DomainException("Category '%s' has subcategories; assign the product to one of them"
					.formatted(category.getName()));
		}

		return category.getId();
	}

	private Category loadCategory(UUID id) {

		var categoryId = new CategoryId(id);

		return categories.findById(categoryId).orElseThrow(() -> new CategoryNotFoundException(categoryId));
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

}
