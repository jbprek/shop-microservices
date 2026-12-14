package com.example.shop.catalog.application;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.platform.kernel.DomainException;
import com.example.platform.kernel.Money;
import com.example.shop.catalog.domain.Category;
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

		var categoryId = resolveCategory(command.categoryId(), command.subcategoryId());
		var subcategoryId = command.subcategoryId() == null ? null : new CategoryId(command.subcategoryId());
		var imageUrl = command.imageUrl() == null || command.imageUrl().isBlank() ? null
				: new ImageUrl(command.imageUrl());

		var product = Product.register(sku, command.name(), Money.of(command.price(), command.currency()),
				categoryId, subcategoryId, imageUrl, command.description(), clock.instant());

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
		return views.toView(load(productId));
	}

	@Override
	@Transactional(readOnly = true)
	public List<ProductView> findAll() {
		return products.findAll().stream().map(views::toView).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<ProductView> search(ProductSearchQuery query) {

		if (query == null || query.isEmpty()) {
			return findAll();
		}

		var categoryId = query.categoryId() == null ? null : loadCategory(query.categoryId()).getId();
		var subcategoryId = query.subcategoryId() == null ? null
				: loadSubcategory(query.subcategoryId(), categoryId).getId();

		return products.findBy(categoryId, subcategoryId).stream().map(views::toView).toList();
	}

	/**
	 * Checks the category and subcategory a product is registered with: the category must exist and be top-level,
	 * a subcategory requires the category and must be one of its children.
	 */
	private CategoryId resolveCategory(UUID categoryId, UUID subcategoryId) {

		if (categoryId == null) {
			if (subcategoryId != null) {
				throw new DomainException("A subcategory requires its category");
			}
			return null;
		}

		var category = loadCategory(categoryId);

		if (!category.isTopLevel()) {
			throw new DomainException("Category %s is a subcategory; pass it as subcategoryId".formatted(categoryId));
		}

		if (subcategoryId != null) {
			loadSubcategory(subcategoryId, category.getId());
		}

		return category.getId();
	}

	/** Loads a subcategory and, if {@code parentId} is given, checks that it is a child of that category. */
	private Category loadSubcategory(UUID subcategoryId, CategoryId parentId) {

		var subcategory = loadCategory(subcategoryId);

		if (subcategory.isTopLevel()) {
			throw new DomainException("Category %s is not a subcategory".formatted(subcategoryId));
		}

		if (parentId != null && !subcategory.isSubcategoryOf(parentId)) {
			throw new DomainException(
					"Subcategory %s does not belong to category %s".formatted(subcategoryId, parentId));
		}

		return subcategory;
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

		return views.toView(product);
	}

}
