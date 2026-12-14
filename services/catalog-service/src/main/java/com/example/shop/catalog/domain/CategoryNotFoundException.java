package com.example.shop.catalog.domain;

import com.example.platform.kernel.ResourceNotFoundException;

public class CategoryNotFoundException extends ResourceNotFoundException {

	public CategoryNotFoundException(CategoryId id) {
		super("Category %s not found".formatted(id));
	}
}
