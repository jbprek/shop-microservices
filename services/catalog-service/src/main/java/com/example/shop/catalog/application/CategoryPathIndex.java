package com.example.shop.catalog.application;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.example.shop.catalog.port.in.CategoryManagement;
import com.example.shop.catalog.port.in.dto.CategoryView;
import com.example.shop.catalog.port.in.dto.CreateCategoryCommand;

/**
 * Resolves category paths such as {@code Hardware > Peripherals > Mouse} to category ids for one import, matching
 * names case-insensitively like the sibling-uniqueness rule does. Loaded once per import; categories created through
 * it are added, so later rows see them.
 */
final class CategoryPathIndex {

	private final CategoryManagement categories;
	private final Map<String, UUID> ids = new HashMap<>();

	CategoryPathIndex(CategoryManagement categories) {

		this.categories = categories;

		categories.findAll().forEach(this::add);
	}

	/**
	 * Splits a path at {@code >} (the separator used for display, {@link CategoryPaths#SEPARATOR}), ignoring the
	 * blanks around it.
	 */
	static List<String> segments(String path) {

		if (path == null || path.isBlank()) {
			throw new IllegalArgumentException("Category path must not be blank");
		}

		var segments = Arrays.stream(path.split(">")).map(String::strip).toList();

		if (segments.stream().anyMatch(String::isEmpty)) {
			throw new IllegalArgumentException("Invalid category path '%s'".formatted(path));
		}

		return segments;
	}

	Optional<UUID> find(List<String> segments) {

		UUID parent = null;

		for (var name : segments) {

			parent = ids.get(key(parent, name));

			if (parent == null) {
				return Optional.empty();
			}
		}

		return Optional.of(parent);
	}

	/**
	 * Creates the missing categories along the path, from the root down.
	 *
	 * @return the names of the created categories; empty if the whole path existed
	 */
	List<String> ensure(List<String> segments) {

		var created = new ArrayList<String>();
		UUID parent = null;

		for (var name : segments) {

			var id = ids.get(key(parent, name));

			if (id == null) {
				var category = categories.create(new CreateCategoryCommand(name, parent));
				add(category);
				created.add(category.name());
				id = category.id();
			}

			parent = id;
		}

		return created;
	}

	private void add(CategoryView category) {
		ids.put(key(category.parentId(), category.name()), category.id());
	}

	private static String key(UUID parent, String name) {
		return parent + "/" + name.strip().toLowerCase(Locale.ROOT);
	}
}
