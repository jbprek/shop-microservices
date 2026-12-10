package com.example.shop.inventory.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.example.platform.events.inventory.StockReservationFailed;
import com.example.platform.events.inventory.StockReserved;

class StockAllocationTest {

	static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

	StockItem mugs = stock(10);
	StockItem teas = stock(1);
	UUID order = UUID.randomUUID();

	@Test
	void reservesAllLinesWhenEverythingIsAvailable() {

		var outcome = StockAllocation.allocate(order,
				List.of(new StockAllocation.Line(mugs, 3), new StockAllocation.Line(teas, 1)), NOW);

		assertThat(outcome.reserved()).isTrue();
		assertThat(outcome.event()).isInstanceOf(StockReserved.class);
		assertThat(mugs.reserved()).isEqualTo(3);
		assertThat(teas.reserved()).isEqualTo(1);
	}

	@Test
	void reservesNothingIfOneLineIsShort() {

		var outcome = StockAllocation.allocate(order,
				List.of(new StockAllocation.Line(mugs, 3), new StockAllocation.Line(teas, 2)), NOW);

		assertThat(outcome.reserved()).isFalse();
		assertThat(outcome.event()).isInstanceOfSatisfying(StockReservationFailed.class,
				event -> assertThat(event.shortages()).singleElement().satisfies(it -> {
					assertThat(it.productId()).isEqualTo(teas.getId().productId());
					assertThat(it.requested()).isEqualTo(2);
					assertThat(it.available()).isEqualTo(1);
				}));
		assertThat(mugs.reserved()).isZero();
		assertThat(teas.reserved()).isZero();
	}

	private static StockItem stock(int onHand) {

		var item = StockItem.track(new StockItemId(UUID.randomUUID()));
		item.receive(onHand);

		return item;
	}
}
