package com.example.shop.orders.adapter.out.persistence;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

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
class OrderEntity {

	@Id
	private UUID id;

	@Column(nullable = false, length = 64)
	private String customerId;

	@Column(nullable = false, length = 20)
	private String status;

	@Column(nullable = false)
	private Instant placedAt;

	private Instant closedAt;

	@Column(length = 500)
	private String closingReason;

	@OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
	@JoinColumn(name = "order_id", nullable = false)
	private List<OrderLineEntity> lines = new ArrayList<>();

	@Version
	private Long version;

	protected OrderEntity() {}

	OrderEntity(UUID id) {
		this.id = id;
	}

	UUID getId() { return id; }
	String getCustomerId() { return customerId; }
	String getStatus() { return status; }
	Instant getPlacedAt() { return placedAt; }
	Instant getClosedAt() { return closedAt; }
	String getClosingReason() { return closingReason; }
	List<OrderLineEntity> getLines() { return lines; }

	void setCustomerId(String customerId) { this.customerId = customerId; }
	void setStatus(String status) { this.status = status; }
	void setPlacedAt(Instant placedAt) { this.placedAt = placedAt; }
	void setClosedAt(Instant closedAt) { this.closedAt = closedAt; }
	void setClosingReason(String reason) { this.closingReason = reason; }
}
