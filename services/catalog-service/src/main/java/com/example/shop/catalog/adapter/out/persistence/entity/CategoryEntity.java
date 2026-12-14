package com.example.shop.catalog.adapter.out.persistence.entity;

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
@Table(name = "catalog_categories")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CategoryEntity {

	@Id
	@Setter(AccessLevel.NONE)
	private UUID id;

	@Column(nullable = false, length = 100)
	private String name;

	/** {@code null} for a top-level category. Kept as a plain id: categories reference each other by identity. */
	@Column(name = "parent_id")
	private UUID parentId;

	/** Optimistic locking; {@code null} marks a new entity for Spring Data. */
	@Version
	@Getter(AccessLevel.NONE)
	@Setter(AccessLevel.NONE)
	private Long version;

	public CategoryEntity(UUID id) {
		this.id = id;
	}
}
