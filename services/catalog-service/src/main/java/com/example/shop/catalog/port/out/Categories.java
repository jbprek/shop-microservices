package com.example.shop.catalog.port.out;

import java.util.List;
import java.util.Optional;

import org.jmolecules.ddd.annotation.Repository;

import com.example.shop.catalog.domain.Category;
import com.example.shop.catalog.domain.CategoryId;

/**
 * Repository of {@link Category} aggregates. Implemented by a persistence adapter.
 */
@Repository
public interface Categories {

	Category save(Category category);

	Optional<Category> findById(CategoryId id);

	/** Case-insensitive name lookup among the children of {@code parentId}, or among top-level categories if null. */
	boolean existsByParentAndName(CategoryId parentId, String name);

	List<Category> findByParent(CategoryId parentId);

	List<Category> findAll();
}
