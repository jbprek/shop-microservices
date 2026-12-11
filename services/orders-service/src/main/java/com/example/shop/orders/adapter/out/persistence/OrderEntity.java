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

	public OrderEntity(UUID id) {
		this.id = id;
	}

	public UUID getId() { return id; }
	public String getCustomerId() { return customerId; }
	public String getStatus() { return status; }
	public Instant getPlacedAt() { return placedAt; }
	public Instant getClosedAt() { return closedAt; }
	public String getClosingReason() { return closingReason; }
	public List<OrderLineEntity> getLines() { return lines; }

	public void setCustomerId(String customerId) { this.customerId = customerId; }
	public void setStatus(String status) { this.status = status; }
	public void setPlacedAt(Instant placedAt) { this.placedAt = placedAt; }
	public void setClosedAt(Instant closedAt) { this.closedAt = closedAt; }
	public void setClosingReason(String reason) { this.closingReason = reason; }
}
