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

	public ProductReplicaEntity(UUID productId) {
		this.productId = productId;
	}

	public UUID getProductId() { return productId; }
	public String getName() { return name; }
	public BigDecimal getPrice() { return price; }
	public String getCurrency() { return currency; }
	public boolean isOrderable() { return orderable; }

	public void setName(String name) { this.name = name; }
	public void setPrice(BigDecimal price) { this.price = price; }
	public void setCurrency(String currency) { this.currency = currency; }
	public void setOrderable(boolean orderable) { this.orderable = orderable; }
}
