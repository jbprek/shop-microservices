package com.example.shop.catalog.domain;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Read-only view of the whole category tree, built from all categories. Resolves the path from a root down to a
 * category (for display, e.g. {@code Hardware › Peripherals › Input devices › Mouse}) and the subtree below a
 * category (for searching).
 * <p>
 * The catalog has few categories compared to products, so the tree is loaded whole once per use case instead of
 * walking it with one query per level.
 */
public class CategoryHierarchy {

	private final Map<CategoryId, Category> byId = new HashMap<>();
	private final Map<CategoryId, List<CategoryId>> childrenByParent = new HashMap<>();

	public CategoryHierarchy(Collection<Category> categories) {

		for (var category : categories) {
			byId.put(category.getId(), category);

			if (!category.isRoot()) {
				childrenByParent.computeIfAbsent(category.getParentId(), key -> new ArrayList<>()).add(category.getId());
			}
		}
	}

	public Optional<Category> find(CategoryId id) {
		return Optional.ofNullable(byId.get(id));
	}

	/** Whether {@code id} has no children, i.e. products may be assigned to it. */
	public boolean isLeaf(CategoryId id) {
		return !childrenByParent.containsKey(id);
	}

	/**
	 * The categories from the root down to (and including) {@code id}; empty if {@code id} is null or unknown.
	 */
	public List<Category> pathTo(CategoryId id) {

		var path = new ArrayList<Category>();
		var visited = new HashSet<CategoryId>();
		var current = id == null ? null : byId.get(id);

		while (current != null) {

			if (!visited.add(current.getId())) {
				throw new IllegalStateException("Category tree contains a cycle at " + current.getId());
			}

			path.add(current);
			current = current.isRoot() ? null : byId.get(current.getParentId());
		}

		Collections.reverse(path);

		return path;
	}

	/**
	 * {@code id} and all categories below it, at any depth.
	 */
	public Set<CategoryId> subtreeOf(CategoryId id) {

		var result = new LinkedHashSet<CategoryId>();
		var pending = new ArrayDeque<CategoryId>();
		pending.add(id);

		while (!pending.isEmpty()) {

			var next = pending.poll();

			if (result.add(next)) {
				pending.addAll(childrenByParent.getOrDefault(next, List.of()));
			}
		}

		return result;
	}
}
