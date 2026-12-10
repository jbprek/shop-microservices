package com.example.shop.catalog.adapter.out.persistence;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.example.shop.catalog.domain.Product;
import com.example.shop.catalog.domain.ProductId;
import com.example.shop.catalog.domain.ProductStatus;
import com.example.shop.catalog.domain.Sku;
import com.example.shop.catalog.port.out.Products;
import com.example.platform.kernel.Money;

/**
 * Implements the {@link Products} repository port with Spring Data JPA and maps between the domain model and the
 * persistence model.
 */
@Component
class JpaProducts implements Products {

	private final ProductJpaRepository repository;

	JpaProducts(ProductJpaRepository repository) {
		this.repository = repository;
	}

	@Override
	public Product save(Product product) {

		// Update the managed entity if it exists (keeps optimistic locking intact), otherwise create it.
		var entity = repository.findById(product.getId().value())
				.orElseGet(() -> new ProductEntity(product.getId().value()));

		entity.setSku(product.sku().value());
		entity.setName(product.name());
		entity.setPrice(product.price().amount());
		entity.setCurrency(product.price().currencyCode());
		entity.setStatus(product.status().name());

		repository.save(entity);

		return product;
	}

	@Override
	public Optional<Product> findById(ProductId id) {
		return repository.findById(id.value()).map(JpaProducts::toDomain);
	}

	@Override
	public boolean existsBySku(Sku sku) {
		return repository.existsBySku(sku.value());
	}

	@Override
	public List<Product> findAll() {
		return repository.findAll().stream().map(JpaProducts::toDomain).toList();
	}

	private static Product toDomain(ProductEntity entity) {

		return Product.restore(new ProductId(entity.getId()), new Sku(entity.getSku()), entity.getName(),
				Money.of(entity.getPrice(), entity.getCurrency()), ProductStatus.valueOf(entity.getStatus()));
	}
}
