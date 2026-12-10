package com.example.platform.events;

/**
 * Kafka topics. Each topic is owned (written) by exactly one service; any service may read it.
 * The {@code .v1} suffix leaves room for an incompatible successor topic.
 */
public final class Topics {

	/** Owner: catalog-service. Events: ProductRegistered, ProductPriceChanged, ProductDiscontinued. Key: productId. */
	public static final String CATALOG_PRODUCTS = "shop.catalog.products.v1";

	/** Owner: orders-service. Events: OrderPlaced, OrderConfirmed, OrderRejected, OrderCancelled, OrderCompleted. Key: orderId. */
	public static final String ORDERS = "shop.orders.orders.v1";

	/** Owner: inventory-service. Events: StockReserved, StockReservationFailed. Key: orderId. */
	public static final String INVENTORY_RESERVATIONS = "shop.inventory.reservations.v1";

	private Topics() {}
}
