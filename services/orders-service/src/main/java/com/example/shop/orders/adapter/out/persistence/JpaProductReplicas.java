package com.example.shop.orders.adapter.out.persistence;

import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.example.platform.kernel.Money;
import com.example.shop.orders.port.out.ProductReplica;
import com.example.shop.orders.port.out.ProductReplicas;

@Component
class JpaProductReplicas implements ProductReplicas {

	private final ProductReplicaJpaRepository repository;

	JpaProductReplicas(ProductReplicaJpaRepository repository) {
		this.repository = repository;
	}

	@Override
	public Optional<ProductReplica> findById(UUID productId) {

		return repository.findById(productId).map(it -> new ProductReplica(it.getProductId(), it.getName(),
				Money.of(it.getPrice(), it.getCurrency()), it.isOrderable()));
	}

	@Override
	public void save(ProductReplica product) {

		var entity = repository.findById(product.productId())
				.orElseGet(() -> new ProductReplicaEntity(product.productId()));

		entity.setName(product.name());
		entity.setPrice(product.price().amount());
		entity.setCurrency(product.price().currencyCode());
		entity.setOrderable(product.orderable());

		repository.save(entity);
	}
}
