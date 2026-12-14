package com.example.shop.catalog.domain;

import java.util.Objects;

import lombok.Getter;

import org.jmolecules.ddd.annotation.AggregateRoot;
import org.jmolecules.ddd.annotation.Identity;

import com.example.platform.kernel.DomainException;

/**
 * Aggregate root for a product category. Categories form a two-level hierarchy: a top-level category (no parent)
 * and its subcategories (parent is a top-level category).
 * <p>
 * Invariants:
 * <ul>
 * <li>A category always has a non-blank name (max. 100 chars).</li>
 * <li>A subcategory's parent is a top-level category (no deeper nesting).</li>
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
	 * @param parentId {@code null} for a top-level category
	 */
	public Category(CategoryId id, String name, CategoryId parentId) {

		this.id = Objects.requireNonNull(id, "Id must not be null");
		this.name = validName(name);
		this.parentId = parentId;
	}

	public static Category topLevel(String name) {
		return new Category(CategoryId.newId(), name, null);
	}

	public static Category subcategoryOf(Category parent, String name) {

		Objects.requireNonNull(parent, "Parent category must not be null");

		if (!parent.isTopLevel()) {
			throw new DomainException(
					"Category %s is itself a subcategory; only two levels are supported".formatted(parent.getName()));
		}

		return new Category(CategoryId.newId(), name, parent.id);
	}

	public boolean isTopLevel() {
		return parentId == null;
	}

	public boolean isSubcategoryOf(CategoryId candidateParent) {
		return parentId != null && parentId.equals(candidateParent);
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
