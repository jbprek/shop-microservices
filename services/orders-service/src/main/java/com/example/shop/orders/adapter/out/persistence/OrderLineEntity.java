package com.example.shop.orders.adapter.out.persistence;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "order_lines")
class OrderLineEntity {

	@Id
	private UUID id;

	@Column(nullable = false)
	private UUID productId;

	@Column(nullable = false, length = 200)
	private String productName;

	@Column(nullable = false)
	private int quantity;

	@Column(nullable = false, precision = 19, scale = 4)
	private BigDecimal unitPrice;

	@Column(nullable = false, length = 3)
	private String currency;

	protected OrderLineEntity() {}

	public OrderLineEntity(UUID id, UUID productId, String productName, int quantity, BigDecimal unitPrice,
			String currency) {

		this.id = id;
		this.productId = productId;
		this.productName = productName;
		this.quantity = quantity;
		this.unitPrice = unitPrice;
		this.currency = currency;
	}

	public UUID getId() { return id; }
	public UUID getProductId() { return productId; }
	public String getProductName() { return productName; }
	public int getQuantity() { return quantity; }
	public BigDecimal getUnitPrice() { return unitPrice; }
	public String getCurrency() { return currency; }
}
