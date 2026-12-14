package com.example.shop.catalog.domain;

import java.util.Objects;

import lombok.Getter;

import org.jmolecules.ddd.annotation.AggregateRoot;
import org.jmolecules.ddd.annotation.Identity;

/**
 * Aggregate root for a product category. Categories form a tree of arbitrary depth, e.g.
 * {@code Hardware → Peripherals → Input devices → Mouse}: each category knows only its parent (by identity); a root
 * category has none. Paths and subtrees are derived by {@link CategoryHierarchy}.
 * <p>
 * Invariants:
 * <ul>
 * <li>A category always has a non-blank name (max. 100 chars).</li>
 * <li>The parent is fixed at creation, so the tree cannot contain cycles.</li>
 * </ul>
 */
@AggregateRoot
@Getter
public class Category {

	@Identity
	private final CategoryId id;
	private final String name;
	private final CategoryId parentId;

	/**
	 * Reconstitutes a category from its persisted state, checking its invariants.
	 *
	 * @param parentId {@code null} for a root category
	 */
	public Category(CategoryId id, String name, CategoryId parentId) {

		this.id = Objects.requireNonNull(id, "Id must not be null");
		this.name = validName(name);
		this.parentId = parentId;

		if (id.equals(parentId)) {
			throw new IllegalArgumentException("A category cannot be its own parent");
		}
	}

	public static Category root(String name) {
		return new Category(CategoryId.newId(), name, null);
	}

	public static Category childOf(Category parent, String name) {

		Objects.requireNonNull(parent, "Parent category must not be null");

		return new Category(CategoryId.newId(), name, parent.id);
	}

	public boolean isRoot() {
		return parentId == null;
	}

	private static String validName(String name) {

		if (name == null || name.isBlank()) {
			throw new IllegalArgumentException("Category name must not be blank");
		}

		var stripped = name.strip();

		if (stripped.length() > 100) {
			throw new IllegalArgumentException("Category name must not exceed 100 characters");
		}

		return stripped;
	}
}
