package com.example.shop.inventory.port.in;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.example.shop.inventory.port.in.dto.StockRequest;
import com.example.shop.inventory.port.in.dto.StockView;

/**
 * Use cases of the inventory context. Driven both by REST (warehouse staff) and by events from other services.
 */
public interface InventoryManagement {

	/** Idempotent: tracking an already tracked product does nothing. */
	void startTracking(UUID productId, String sku);

	StockView receive(UUID productId, int quantity);

	/**
	 * Sets stock on hand of the product with this SKU (case-insensitive) to a counted quantity. Idempotent.
	 *
	 * @throws com.example.shop.inventory.domain.StockItemNotFoundException if no product with this SKU is tracked (yet)
	 */
	StockView recount(String sku, int onHand);

	/** The stock of the product with this SKU (case-insensitive), if tracked. */
	Optional<StockView> findBySku(String sku);

	/** Idempotent per order. */
	void reserve(UUID orderId, List<StockRequest> requests);

	/** Idempotent per order. */
	void release(UUID orderId, List<UUID> productIds);

	Optional<StockView> find(UUID productId);

	List<StockView> findAll();
}
