package com.example.shop.catalog.port.in;

import java.util.List;
import java.util.UUID;

import com.example.shop.catalog.port.in.dto.CategoryView;
import com.example.shop.catalog.port.in.dto.CreateCategoryCommand;

/**
 * Use cases for managing the category hierarchy (top-level categories and their subcategories).
 */
public interface CategoryManagement {

	CategoryView create(CreateCategoryCommand command);

	CategoryView get(UUID categoryId);

	List<CategoryView> findAll();

	List<CategoryView> subcategories(UUID categoryId);
}
