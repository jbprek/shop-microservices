package com.example.shop.inventory.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.example.platform.kernel.DomainException;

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

	@Test
	void recountSetsAbsoluteStockAndIsIdempotent() {

		item.receive(3);

		assertThat(item.recount(10)).isTrue();
		assertThat(item.getOnHand()).isEqualTo(10);
		assertThat(item.recount(10)).isFalse();
	}

	@Test
	void recountNeverDropsBelowReservedStock() {

		item.receive(10);
		item.reserve(UUID.randomUUID(), 4);

		assertThatThrownBy(() -> item.recount(3)).isInstanceOf(DomainException.class).hasMessageContaining("reserved");
		assertThatThrownBy(() -> item.recount(-1)).isInstanceOf(IllegalArgumentException.class);
		assertThat(item.recount(4)).isTrue();
		assertThat(item.available()).isZero();
	}
}
