package com.example.shop.catalog.port.in;

import java.util.List;
import java.util.UUID;

import com.example.shop.catalog.port.in.dto.ChangePriceCommand;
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
}
