package com.example.shop.inventory.adapter.out.persistence.entity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "inventory_stock_items")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StockItemEntity {

	@Id
	@Setter(AccessLevel.NONE)
	private UUID productId;

	@Column(length = 32, unique = true)
	private String sku;

	@Column(nullable = false)
	private int onHand;

	@ElementCollection(fetch = FetchType.EAGER)
	@CollectionTable(name = "inventory_reservations", joinColumns = @JoinColumn(name = "product_id"))
	@MapKeyColumn(name = "order_id")
	@Column(name = "quantity", nullable = false)
	private Map<UUID, Integer> reservations = new HashMap<>();

	/**
	 * Concurrent reservations for the same product (two orders processed in parallel) are detected here and the
	 * losing listener fails; its event publication stays incomplete and is retried.
	 */
	@Version
	@Getter(AccessLevel.NONE)
	@Setter(AccessLevel.NONE)
	private Long version;

	public StockItemEntity(UUID productId) {
		this.productId = productId;
	}

	/** Replaces the reservations in place: the collection stays the one Hibernate tracks. */
	public void setReservations(Map<UUID, Integer> reservations) {
		this.reservations.clear();
		this.reservations.putAll(reservations);
	}
}
