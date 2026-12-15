package com.example.shop.catalog.adapter.out.persistence;

import java.util.Optional;
import java.util.Set;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

import com.example.platform.kernel.Page;
import com.example.platform.kernel.PageRequest;

import com.example.shop.catalog.adapter.out.persistence.entity.ProductEntity;
import com.example.shop.catalog.domain.CategoryId;
import com.example.shop.catalog.domain.Product;
import com.example.shop.catalog.domain.ProductId;
import com.example.shop.catalog.domain.Sku;
import com.example.shop.catalog.port.out.Products;

/**
 * Implements the {@link Products} repository port with Spring Data JPA and maps between the domain model and the
 * persistence model.
 */
@Component
class JpaProducts implements Products {

	/** A unique last key keeps the order total, so no product appears on two pages or on none. */
	private static final Sort ORDER = Sort.by("name", "id");

	private final ProductJpaRepository repository;
	private final ProductEntityMapper mapper;

	JpaProducts(ProductJpaRepository repository, ProductEntityMapper mapper) {
		this.repository = repository;
		this.mapper = mapper;
	}

	@Override
	public Product save(Product product) {

		// Update the managed entity if it exists (keeps optimistic locking intact), otherwise create it.
		var entity = repository.findById(product.getId().value())
				.orElseGet(() -> new ProductEntity(product.getId().value()));

		mapper.copyState(product, entity);

		repository.save(entity);

		return product;
	}

	@Override
	public Optional<Product> findById(ProductId id) {
		return repository.findById(id.value()).map(mapper::toDomain);
	}

	@Override
	public boolean existsBySku(Sku sku) {
		return repository.existsBySku(sku.value());
	}

	@Override
	public Optional<Product> findBySku(Sku sku) {
		return repository.findBySku(sku.value()).map(mapper::toDomain);
	}

	@Override
	public Page<Product> findAll(PageRequest page) {
		return toPage(repository.findAll(pageable(page)), page);
	}

	@Override
	public boolean existsByCategory(CategoryId categoryId) {
		return repository.existsByCategoryId(categoryId.value());
	}

	@Override
	public Page<Product> findByCategoryIn(Set<CategoryId> categoryIds, PageRequest page) {

		if (categoryIds.isEmpty()) {
			return Page.empty(page);
		}

		var ids = categoryIds.stream().map(CategoryId::value).toList();

		return toPage(repository.findByCategoryIdIn(ids, pageable(page)), page);
	}

	private static Pageable pageable(PageRequest page) {
		return org.springframework.data.domain.PageRequest.of(page.page(), page.size(), ORDER);
	}

	private Page<Product> toPage(org.springframework.data.domain.Page<ProductEntity> result, PageRequest page) {
		return Page.of(result.map(mapper::toDomain).getContent(), page, result.getTotalElements());
	}

}
