package com.example.shop.catalog.domain;

import com.example.platform.kernel.ResourceNotFoundException;

public class ProductNotFoundException extends ResourceNotFoundException {

	public ProductNotFoundException(ProductId id) {
		super("Product %s not found".formatted(id));
	}
}
