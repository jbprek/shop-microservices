package com.example.shop.catalog.port.out;

import java.util.List;
import java.util.Optional;

import org.jmolecules.ddd.annotation.Repository;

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

	List<Product> findAll();

	/**
	 * Products of a subcategory if {@code subcategoryId} is given, otherwise of a category (including all its
	 * subcategories), otherwise all products.
	 */
	List<Product> findBy(CategoryId categoryId, CategoryId subcategoryId);
}
