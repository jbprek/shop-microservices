package com.example.shop.catalog.domain;

import com.example.platform.kernel.DomainException;

public class DuplicateSkuException extends DomainException {

	public DuplicateSkuException(Sku sku) {
		super("A product with SKU %s already exists".formatted(sku));
	}
}
