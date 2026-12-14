package com.example.shop.inventory.adapter.in.messaging.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

import org.springframework.data.domain.Persistable;

/**
 * Inbox entry: the id of an event this service already handled. Written in the same transaction as the handling,
 * so "handled" and "recorded as handled" can never diverge.
 */
@Entity
@Table(name = "inbox_processed_events")
public class ProcessedEvent implements Persistable<UUID> {

	@Id
	private UUID eventId;

	@Column(nullable = false, length = 100)
	private String eventType;

	@Column(nullable = false)
	private Instant processedAt;

	@Transient
	private boolean isNew = true;

	protected ProcessedEvent() {
		this.isNew = false;
	}

	public ProcessedEvent(UUID eventId, String eventType, Instant processedAt) {
		this.eventId = eventId;
		this.eventType = eventType;
		this.processedAt = processedAt;
	}

	@Override
	public UUID getId() {
		return eventId;
	}

	/**
	 * Always persisted with INSERT (never merged), so a concurrent duplicate fails on the primary key.
	 */
	@Override
	public boolean isNew() {
		return isNew;
	}
}
