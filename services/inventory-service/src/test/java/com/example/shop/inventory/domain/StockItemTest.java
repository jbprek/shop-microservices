package com.example.shop.inventory.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;

class StockItemTest {

	StockItem item = StockItem.track(new StockItemId(UUID.randomUUID()));

	@Test
	void reservesAvailableStock() {

		item.receive(10);

		assertThat(item.reserve(UUID.randomUUID(), 4)).isEqualTo(ReservationResult.RESERVED);
		assertThat(item.available()).isEqualTo(6);
	}

	@Test
	void reservingTwiceForTheSameOrderIsIdempotent() {

		item.receive(10);
		var order = UUID.randomUUID();
		item.reserve(order, 4);

		assertThat(item.canReserve(order, 4)).isTrue();
		assertThat(item.reserve(order, 4)).isEqualTo(ReservationResult.ALREADY_RESERVED);
		assertThat(item.reserved()).isEqualTo(4);
	}

	@Test
	void refusesToOverReserve() {

		item.receive(2);

		assertThat(item.canReserve(UUID.randomUUID(), 3)).isFalse();
		assertThat(item.reserve(UUID.randomUUID(), 3)).isEqualTo(ReservationResult.INSUFFICIENT_STOCK);
		assertThat(item.reserved()).isZero();
	}

	@Test
	void releasingIsIdempotent() {

		item.receive(5);
		var order = UUID.randomUUID();
		item.reserve(order, 5);

		item.release(order);
		item.release(order);

		assertThat(item.available()).isEqualTo(5);
	}
}
