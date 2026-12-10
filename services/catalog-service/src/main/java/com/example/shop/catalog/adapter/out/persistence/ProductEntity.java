package com.example.shop.catalog.adapter.out.persistence;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "catalog_products")
class ProductEntity {

	@Id
	private UUID id;

	@Column(nullable = false, unique = true, length = 32)
	private String sku;

	@Column(nullable = false, length = 200)
	private String name;

	@Column(nullable = false, precision = 19, scale = 4)
	private BigDecimal price;

	@Column(nullable = false, length = 3)
	private String currency;

	@Column(nullable = false, length = 20)
	private String status;

	/** Optimistic locking; {@code null} marks a new entity for Spring Data. */
	@Version
	private Long version;

	protected ProductEntity() {}

	ProductEntity(UUID id) {
		this.id = id;
	}

	UUID getId() { return id; }
	String getSku() { return sku; }
	String getName() { return name; }
	BigDecimal getPrice() { return price; }
	String getCurrency() { return currency; }
	String getStatus() { return status; }

	void setSku(String sku) { this.sku = sku; }
	void setName(String name) { this.name = name; }
	void setPrice(BigDecimal price) { this.price = price; }
	void setCurrency(String currency) { this.currency = currency; }
	void setStatus(String status) { this.status = status; }
}
