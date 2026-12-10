package com.example.shop.orders.adapter.out.persistence;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.example.shop.orders.domain.CustomerId;
import com.example.shop.orders.domain.Order;
import com.example.shop.orders.domain.OrderId;
import com.example.shop.orders.domain.OrderLine;
import com.example.shop.orders.domain.OrderLineId;
import com.example.shop.orders.domain.OrderStatus;
import com.example.shop.orders.domain.ProductRef;
import com.example.shop.orders.domain.Quantity;
import com.example.shop.orders.port.out.Orders;
import com.example.platform.kernel.Money;

@Component
class JpaOrders implements Orders {

	private final OrderJpaRepository repository;

	JpaOrders(OrderJpaRepository repository) {
		this.repository = repository;
	}

	@Override
	public Order save(Order order) {

		var entity = repository.findById(order.getId().value()).orElseGet(() -> newEntity(order));

		// Lines are immutable after placement – only the order's state changes.
		entity.setStatus(order.status().name());
		entity.setClosedAt(order.closedAt());
		entity.setClosingReason(order.closingReason());

		repository.save(entity);

		return order;
	}

	@Override
	public Optional<Order> findById(OrderId id) {
		return repository.findById(id.value()).map(JpaOrders::toDomain);
	}

	@Override
	public List<Order> findByCustomer(CustomerId customer) {
		return repository.findByCustomerIdOrderByPlacedAtDesc(customer.value()).stream()
				.map(JpaOrders::toDomain)
				.toList();
	}

	private static OrderEntity newEntity(Order order) {

		var entity = new OrderEntity(order.getId().value());
		entity.setCustomerId(order.customer().value());
		entity.setPlacedAt(order.placedAt());

		order.lines().forEach(line -> entity.getLines().add(new OrderLineEntity(line.getId().value(),
				line.product().id(), line.productName(), line.quantity().value(), line.unitPrice().amount(),
				line.unitPrice().currencyCode())));

		return entity;
	}

	private static Order toDomain(OrderEntity entity) {

		var lines = entity.getLines().stream()
				.map(it -> OrderLine.restore(new OrderLineId(it.getId()), new ProductRef(it.getProductId()),
						it.getProductName(), new Quantity(it.getQuantity()), Money.of(it.getUnitPrice(), it.getCurrency())))
				.toList();

		return Order.restore(new OrderId(entity.getId()), new CustomerId(entity.getCustomerId()), lines,
				entity.getPlacedAt(), OrderStatus.valueOf(entity.getStatus()), entity.getClosingReason(),
				entity.getClosedAt());
	}
}
