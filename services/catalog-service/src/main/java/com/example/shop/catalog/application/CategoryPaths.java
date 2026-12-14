package com.example.shop.catalog.application;

import java.util.List;
import java.util.stream.Collectors;

import com.example.shop.catalog.domain.Category;
import com.example.shop.catalog.port.in.dto.CategoryRef;

/**
 * Renders a category path (root first) for the read models.
 */
final class CategoryPaths {

	static final String SEPARATOR = " > ";

	private CategoryPaths() {}

	static List<CategoryRef> refs(List<Category> path) {
		return path.stream().map(category -> new CategoryRef(category.getId().value(), category.getName())).toList();
	}

	/** E.g. {@code Hardware > Peripherals > Input devices > Mouse}; {@code null} for an empty path. */
	static String name(List<Category> path) {
		return path.isEmpty() ? null : path.stream().map(Category::getName).collect(Collectors.joining(SEPARATOR));
	}
}
