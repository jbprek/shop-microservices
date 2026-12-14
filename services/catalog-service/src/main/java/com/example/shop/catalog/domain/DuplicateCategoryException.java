package com.example.shop.catalog.domain;

import com.example.platform.kernel.DomainException;

public class DuplicateCategoryException extends DomainException {

	public DuplicateCategoryException(String name) {
		super("A category named '%s' already exists at this level".formatted(name));
	}
}
