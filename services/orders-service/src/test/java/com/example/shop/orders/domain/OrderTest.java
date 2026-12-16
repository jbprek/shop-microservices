package com.example.shop.orders.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.example.platform.events.orders.OrderCancelled;
import com.example.platform.events.orders.OrderCompleted;
import com.example.platform.events.orders.OrderConfirmed;
import com.example.platform.events.orders.OrderPlaced;
import com.example.platform.events.orders.OrderRejected;
import com.example.platform.events.orders.OrderedItem;
import com.example.platform.kernel.Money;

class OrderTest {

	static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");
	static final ProductRef MUG = new ProductRef(UUID.randomUUID());
	static final ProductRef TEA = new ProductRef(UUID.randomUUID());

	@Test
	void placingComputesTotalAndRecordsEvent() {

		var order = place(item(MUG, 2, "4.50"), item(TEA, 1, "7.00"));

		assertThat(order.getStatus()).isEqualTo(OrderStatus.PLACED);
		assertThat(order.isAwaitingStock()).isTrue();
		assertThat(order.total()).isEqualTo(Money.of("16.00", "EUR"));
		assertThat(order.pullDomainEvents()).singleElement()
				.isInstanceOfSatisfying(OrderPlaced.class, event -> {
					assertThat(event.total()).isEqualByComparingTo("16.00");
					assertThat(event.items()).containsExactly(new OrderedItem(MUG.id(), 2), new OrderedItem(TEA.id(), 1));
					assertThat(event.partitionKey()).isEqualTo(order.getId().value().toString());
				});
	}

	@Test
	void keepsTheCustomersNameForStaffWhenGiven() {

		assertThat(place(item(MUG, 1, "4.50")).getCustomerName()).isEqualTo("alice");
		assertThat(Order.place(new CustomerId("id-1"), "  bob ", List.of(item(MUG, 1, "4.50")), NOW).getCustomerName())
				.isEqualTo("bob");
		assertThat(Order.place(new CustomerId("id-1"), " ", List.of(item(MUG, 1, "4.50")), NOW).getCustomerName())
				.isNull();
	}

	@Test
	void consolidatesLinesForTheSameProduct() {

		var order = place(item(MUG, 2, "4.50"), item(MUG, 3, "4.50"));

		assertThat(order.getLines()).singleElement()
				.satisfies(line -> assertThat(line.getQuantity()).isEqualTo(new Quantity(5)));
	}

	@Test
	void happyPathPlacedConfirmedCompleted() {

		var order = place(item(MUG, 1, "4.50"));
		order.pullDomainEvents();

		order.confirm(NOW);
		assertThat(order.pullDomainEvents()).singleElement().isInstanceOf(OrderConfirmed.class);

		order.complete(NOW);
		assertThat(order.getStatus()).isEqualTo(OrderStatus.COMPLETED);
		assertThat(order.pullDomainEvents()).singleElement().isInstanceOf(OrderCompleted.class);
	}

	@Test
	void rejectionIsFinal() {

		var order = place(item(MUG, 1, "4.50"));
		order.reject("Insufficient stock", NOW);

		assertThat(order.getStatus()).isEqualTo(OrderStatus.REJECTED);
		assertThat(order.getClosingReason()).isEqualTo("Insufficient stock");
		assertThat(order.pullDomainEvents()).last().isInstanceOf(OrderRejected.class);

		assertThatExceptionOfType(OrderException.class).isThrownBy(() -> order.cancel("x", NOW));
		assertThatExceptionOfType(OrderException.class).isThrownBy(() -> order.confirm(NOW));
	}

	@Test
	void canCancelPlacedOrConfirmedButNotCompleted() {

		var placed = place(item(MUG, 1, "4.50"));
		placed.cancel("Changed my mind", NOW);
		assertThat(placed.pullDomainEvents()).last().isInstanceOf(OrderCancelled.class);

		var confirmed = place(item(MUG, 1, "4.50"));
		confirmed.confirm(NOW);
		confirmed.cancel(null, NOW);
		assertThat(confirmed.getClosingReason()).isEqualTo("No reason given");

		var completed = place(item(MUG, 1, "4.50"));
		completed.confirm(NOW);
		completed.complete(NOW);
		assertThatExceptionOfType(OrderException.class).isThrownBy(() -> completed.cancel("too late", NOW));
	}

	@Test
	void cannotCompleteBeforeStockIsConfirmed() {
		assertThatExceptionOfType(OrderException.class)
				.isThrownBy(() -> place(item(MUG, 1, "4.50")).complete(NOW));
	}

	@Test
	void rejectsEmptyOrdersAndMixedCurrencies() {

		assertThatExceptionOfType(OrderException.class).isThrownBy(OrderTest::place);
		assertThatExceptionOfType(OrderException.class).isThrownBy(() -> Order.place(new CustomerId("alice"), "alice",
				List.of(item(MUG, 1, "4.50"), new PricedItem(TEA, "Tea", new Quantity(1), Money.of("7", "USD"))), NOW));
	}

	private static Order place(PricedItem... items) {
		return Order.place(new CustomerId("alice"), "alice", List.of(items), NOW);
	}

	private static PricedItem item(ProductRef product, int quantity, String price) {
		return new PricedItem(product, "Product", new Quantity(quantity), Money.of(price, "EUR"));
	}
}
