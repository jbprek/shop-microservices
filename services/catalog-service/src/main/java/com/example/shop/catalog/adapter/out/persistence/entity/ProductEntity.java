package com.example.shop.catalog.adapter.out.persistence.entity;

import java.math.BigDecimal;
import java.util.UUID;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "catalog_products")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductEntity {

	@Id
	@Setter(AccessLevel.NONE)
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

	/** The product's leaf category; plain id, the category is a separate aggregate. */
	@Column(nullable = false)
	private UUID categoryId;

	@Column(length = 2048)
	private String imageUrl;

	@Column(length = 4000)
	private String description;

	/** Optimistic locking; {@code null} marks a new entity for Spring Data. */
	@Version
	@Getter(AccessLevel.NONE)
	@Setter(AccessLevel.NONE)
	private Long version;

	public ProductEntity(UUID id) {
		this.id = id;
	}
}
