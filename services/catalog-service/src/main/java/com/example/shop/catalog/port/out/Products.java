package com.example.shop.catalog.port.out;

import java.util.Optional;
import java.util.Set;

import org.jmolecules.ddd.annotation.Repository;

import com.example.platform.kernel.Page;
import com.example.platform.kernel.PageRequest;
import com.example.shop.catalog.domain.CategoryId;
import com.example.shop.catalog.domain.Product;
import com.example.shop.catalog.domain.ProductId;
import com.example.shop.catalog.domain.Sku;

/**
 * Repository (a collection-like abstraction) of {@link Product} aggregates. Implemented by a persistence adapter.
 */
@Repository
public interface Products {

	Product save(Product product);

	Optional<Product> findById(ProductId id);

	boolean existsBySku(Sku sku);

	Optional<Product> findBySku(Sku sku);

	/** One page of all products, ordered by name and then id (so that pages are stable). */
	Page<Product> findAll(PageRequest page);

	boolean existsByCategory(CategoryId categoryId);

	/** One page of the products whose category is one of {@code categoryIds}, ordered like {@link #findAll}. */
	Page<Product> findByCategoryIn(Set<CategoryId> categoryIds, PageRequest page);
}
