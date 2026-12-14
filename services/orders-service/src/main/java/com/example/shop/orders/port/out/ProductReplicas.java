package com.example.shop.orders.port.out;

import java.util.Optional;
import java.util.UUID;

import com.example.shop.orders.port.out.dto.ProductReplica;

/**
 * Storage of the local product replica.
 */
public interface ProductReplicas {

	Optional<ProductReplica> findById(UUID productId);

	void save(ProductReplica product);
}
