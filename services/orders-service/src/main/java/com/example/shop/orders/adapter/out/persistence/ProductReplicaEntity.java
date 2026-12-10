package com.example.shop.orders.adapter.out.persistence;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "product_replicas")
class ProductReplicaEntity {

	@Id
	private UUID productId;

	@Column(nullable = false, length = 200)
	private String name;

	@Column(nullable = false, precision = 19, scale = 4)
	private BigDecimal price;

	@Column(nullable = false, length = 3)
	private String currency;

	@Column(nullable = false)
	private boolean orderable;

	@Version
	private Long version;

	protected ProductReplicaEntity() {}

	ProductReplicaEntity(UUID productId) {
		this.productId = productId;
	}

	UUID getProductId() { return productId; }
	String getName() { return name; }
	BigDecimal getPrice() { return price; }
	String getCurrency() { return currency; }
	boolean isOrderable() { return orderable; }

	void setName(String name) { this.name = name; }
	void setPrice(BigDecimal price) { this.price = price; }
	void setCurrency(String currency) { this.currency = currency; }
	void setOrderable(boolean orderable) { this.orderable = orderable; }
}
