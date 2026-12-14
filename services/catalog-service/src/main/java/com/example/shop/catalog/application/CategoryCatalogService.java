package com.example.shop.catalog.application;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.shop.catalog.domain.Category;
import com.example.shop.catalog.domain.CategoryId;
import com.example.shop.catalog.domain.CategoryNotFoundException;
import com.example.shop.catalog.domain.DuplicateCategoryException;
import com.example.shop.catalog.port.in.CategoryManagement;
import com.example.shop.catalog.port.in.dto.CategoryView;
import com.example.shop.catalog.port.in.dto.CreateCategoryCommand;
import com.example.shop.catalog.port.out.Categories;

@Service
@Transactional
class CategoryCatalogService implements CategoryManagement {

	private final Categories categories;
	private final CategoryViewMapper views;

	CategoryCatalogService(Categories categories, CategoryViewMapper views) {
		this.categories = categories;
		this.views = views;
	}

	@Override
	public CategoryView create(CreateCategoryCommand command) {

		var category = command.parentId() == null
				? Category.topLevel(command.name())
				: Category.subcategoryOf(load(command.parentId()), command.name());

		if (categories.existsByParentAndName(category.getParentId(), category.getName())) {
			throw new DuplicateCategoryException(category.getName());
		}

		return views.toView(categories.save(category));
	}

	@Override
	@Transactional(readOnly = true)
	public CategoryView get(UUID categoryId) {
		return views.toView(load(categoryId));
	}

	@Override
	@Transactional(readOnly = true)
	public List<CategoryView> findAll() {
		return categories.findAll().stream().map(views::toView).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<CategoryView> subcategories(UUID categoryId) {

		var parent = load(categoryId);

		return categories.findByParent(parent.getId()).stream().map(views::toView).toList();
	}

	private Category load(UUID id) {

		var categoryId = new CategoryId(id);

		return categories.findById(categoryId).orElseThrow(() -> new CategoryNotFoundException(categoryId));
	}
}
