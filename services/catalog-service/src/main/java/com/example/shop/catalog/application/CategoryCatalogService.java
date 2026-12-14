package com.example.shop.catalog.application;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.platform.kernel.DomainException;
import com.example.shop.catalog.domain.Category;
import com.example.shop.catalog.domain.CategoryHierarchy;
import com.example.shop.catalog.domain.CategoryId;
import com.example.shop.catalog.domain.CategoryNotFoundException;
import com.example.shop.catalog.domain.DuplicateCategoryException;
import com.example.shop.catalog.port.in.CategoryManagement;
import com.example.shop.catalog.port.in.dto.CategoryView;
import com.example.shop.catalog.port.in.dto.CreateCategoryCommand;
import com.example.shop.catalog.port.out.Categories;
import com.example.shop.catalog.port.out.Products;

@Service
@Transactional
class CategoryCatalogService implements CategoryManagement {

	private final Categories categories;
	private final Products products;
	private final CategoryViewMapper views;

	CategoryCatalogService(Categories categories, Products products, CategoryViewMapper views) {
		this.categories = categories;
		this.products = products;
		this.views = views;
	}

	/**
	 * Products sit on leaf categories only, so a category that already has products cannot get children: they would
	 * end up on an inner category.
	 */
	@Override
	public CategoryView create(CreateCategoryCommand command) {

		var category = command.parentId() == null
				? Category.root(command.name())
				: Category.childOf(leafOrEmptyParent(command.parentId()), command.name());

		if (categories.existsByParentAndName(category.getParentId(), category.getName())) {
			throw new DuplicateCategoryException(category.getName());
		}

		categories.save(category);

		return views.toView(category, hierarchy());
	}

	@Override
	@Transactional(readOnly = true)
	public CategoryView get(UUID categoryId) {
		return views.toView(load(categoryId), hierarchy());
	}

	@Override
	@Transactional(readOnly = true)
	public List<CategoryView> findAll() {

		var all = categories.findAll();
		var hierarchy = new CategoryHierarchy(all);

		return all.stream().map(category -> views.toView(category, hierarchy)).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<CategoryView> children(UUID categoryId) {

		var parent = load(categoryId);
		var hierarchy = hierarchy();

		return categories.findByParent(parent.getId()).stream().map(child -> views.toView(child, hierarchy)).toList();
	}

	private Category leafOrEmptyParent(UUID parentId) {

		var parent = load(parentId);

		if (products.existsByCategory(parent.getId())) {
			throw new DomainException("Category '%s' has products; it cannot get subcategories"
					.formatted(parent.getName()));
		}

		return parent;
	}

	private CategoryHierarchy hierarchy() {
		return new CategoryHierarchy(categories.findAll());
	}

	private Category load(UUID id) {

		var categoryId = new CategoryId(id);

		return categories.findById(categoryId).orElseThrow(() -> new CategoryNotFoundException(categoryId));
	}
}
