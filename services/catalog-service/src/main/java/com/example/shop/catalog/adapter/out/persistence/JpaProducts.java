package com.example.shop.catalog.adapter.out.persistence;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Component;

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
	public List<Product> findAll() {
		return repository.findAll().stream().map(mapper::toDomain).toList();
	}

	@Override
	public boolean existsByCategory(CategoryId categoryId) {
		return repository.existsByCategoryId(categoryId.value());
	}

	@Override
	public List<Product> findByCategoryIn(Set<CategoryId> categoryIds) {

		if (categoryIds.isEmpty()) {
			return List.of();
		}

		var ids = categoryIds.stream().map(CategoryId::value).toList();

		return repository.findByCategoryIdIn(ids).stream().map(mapper::toDomain).toList();
	}

}
