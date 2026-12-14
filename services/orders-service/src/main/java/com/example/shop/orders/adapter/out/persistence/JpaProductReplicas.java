package com.example.shop.orders.adapter.out.persistence;

import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.example.shop.orders.adapter.out.persistence.entity.ProductReplicaEntity;
import com.example.shop.orders.port.out.dto.ProductReplica;
import com.example.shop.orders.port.out.ProductReplicas;

@Component
class JpaProductReplicas implements ProductReplicas {

	private final ProductReplicaJpaRepository repository;
	private final ProductReplicaEntityMapper mapper;

	JpaProductReplicas(ProductReplicaJpaRepository repository, ProductReplicaEntityMapper mapper) {
		this.repository = repository;
		this.mapper = mapper;
	}

	@Override
	public Optional<ProductReplica> findById(UUID productId) {

		return repository.findById(productId).map(mapper::toDomain);
	}

	@Override
	public void save(ProductReplica product) {

		var entity = repository.findById(product.productId())
				.orElseGet(() -> new ProductReplicaEntity(product.productId()));

		mapper.copyState(product, entity);

		repository.save(entity);
	}
}
