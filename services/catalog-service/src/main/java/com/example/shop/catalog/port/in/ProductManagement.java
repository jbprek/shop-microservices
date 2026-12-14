package com.example.shop.catalog.port.in;

import java.util.List;
import java.util.UUID;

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

	List<ProductView> findAll();

	/** Lists products filtered by category and/or subcategory; an empty query lists all products. */
	List<ProductView> search(ProductSearchQuery query);
}
