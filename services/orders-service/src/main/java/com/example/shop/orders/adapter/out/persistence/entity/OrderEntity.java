package com.example.shop.orders.adapter.out.persistence.entity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "orders")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OrderEntity {

	@Id
	@Setter(AccessLevel.NONE)
	private UUID id;

	@Column(nullable = false, length = 64)
	private String customerId;

	@Column(length = 255)
	private String customerName;

	@Column(nullable = false, length = 20)
	private String status;

	@Column(nullable = false)
	private Instant placedAt;

	private Instant closedAt;

	@Column(length = 500)
	private String closingReason;

	@OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
	@JoinColumn(name = "order_id", nullable = false)
	@Setter(AccessLevel.NONE) // must stay the collection instance Hibernate tracks
	private List<OrderLineEntity> lines = new ArrayList<>();

	@Version
	@Getter(AccessLevel.NONE)
	@Setter(AccessLevel.NONE)
	private Long version;

	public OrderEntity(UUID id) {
		this.id = id;
	}
}
