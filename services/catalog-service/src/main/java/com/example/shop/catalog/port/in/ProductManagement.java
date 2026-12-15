package com.example.shop.catalog.port.in;

import java.util.Optional;
import java.util.UUID;

import com.example.platform.kernel.Page;
import com.example.platform.kernel.PageRequest;

import com.example.shop.catalog.port.in.dto.ChangePriceCommand;
import com.example.shop.catalog.port.in.dto.ProductSearchQuery;
import com.example.shop.catalog.port.in.dto.ProductView;
import com.example.shop.catalog.port.in.dto.RegisterProductCommand;

/**
 * Use cases for managing the product catalog.
 */
public interface ProductManagement {

	ProductView register(RegisterProductCommand command);

	ProductView changePrice(ChangePriceCommand command);

	ProductView discontinue(UUID productId);

	ProductView get(UUID productId);

	/** The product with this SKU (case-insensitive), if any. */
	Optional<ProductView> findBySku(String sku);

	/**
	 * One page of the products in a category or any category below it; an empty query lists all products. Products
	 * are ordered by name and then id.
	 */
	Page<ProductView> search(ProductSearchQuery query, PageRequest page);
}
