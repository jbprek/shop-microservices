package com.example.shop.catalog.port.out;

import java.util.List;
import java.util.Optional;

import org.jmolecules.ddd.types.Repository;

import com.example.shop.catalog.domain.Product;
import com.example.shop.catalog.domain.ProductId;
import com.example.shop.catalog.domain.Sku;

/**
 * Repository (a collection-like abstraction) of {@link Product} aggregates. Implemented by a persistence adapter.
 */
public interface Products extends Repository<Product, ProductId> {

	Product save(Product product);

	Optional<Product> findById(ProductId id);

	boolean existsBySku(Sku sku);

	List<Product> findAll();
}
