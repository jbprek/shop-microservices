package com.example.shop.inventory.domain;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.jmolecules.ddd.annotation.Service;

import com.example.platform.events.IntegrationEvent;
import com.example.platform.events.inventory.StockReservationFailed;
import com.example.platform.events.inventory.StockReservationFailed.Shortage;
import com.example.platform.events.inventory.StockReserved;

/**
 * Domain service: reserves stock for all lines of an order – <em>all or nothing</em>.
 * <p>
 * A domain service because the rule spans several {@link StockItem} aggregates. Its outcome is the reply in the
 * reservation saga: {@link StockReserved} or {@link StockReservationFailed}.
 */
@Service
public final class StockAllocation {

	private StockAllocation() {}

	public record Line(StockItem item, int quantity) {

		public Line {
			Objects.requireNonNull(item);
		}
	}

	public record Outcome(boolean reserved, IntegrationEvent event) {}

	public static Outcome allocate(UUID orderId, List<Line> lines, Instant now) {

		var shortages = lines.stream()
				.filter(it -> !it.item().canReserve(orderId, it.quantity()))
				.map(it -> new Shortage(it.item().getId().productId(), it.quantity(), it.item().available()))
				.toList();

		if (!shortages.isEmpty()) {
			return new Outcome(false, StockReservationFailed.of(orderId, shortages, now));
		}

		lines.forEach(it -> it.item().reserve(orderId, it.quantity()));

		return new Outcome(true, StockReserved.of(orderId, now));
	}
}
