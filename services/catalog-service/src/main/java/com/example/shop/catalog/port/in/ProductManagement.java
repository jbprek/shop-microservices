package com.example.shop.catalog.port.in;

import java.util.List;
import java.util.UUID;

/**
 * Use cases for managing the product catalog.
 */
public interface ProductManagement {

	ProductView register(RegisterProductCommand command);

	ProductView changePrice(ChangePriceCommand command);

	ProductView discontinue(UUID productId);

	ProductView get(UUID productId);

	List<ProductView> findAll();
}
