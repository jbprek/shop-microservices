package com.example.shop.orders.adapter.out.persistence;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.example.shop.orders.domain.CustomerId;
import com.example.shop.orders.domain.Order;
import com.example.shop.orders.domain.OrderId;
import com.example.shop.orders.port.out.Orders;

@Component
class JpaOrders implements Orders {

	private final OrderJpaRepository repository;
	private final OrderEntityMapper mapper;

	JpaOrders(OrderJpaRepository repository, OrderEntityMapper mapper) {
		this.repository = repository;
		this.mapper = mapper;
	}

	@Override
	public Order save(Order order) {

		var entity = repository.findById(order.getId().value()).orElseGet(() -> mapper.toNewEntity(order));
		mapper.copyState(order, entity);
		repository.save(entity);

		return order;
	}

	@Override
	public Optional<Order> findById(OrderId id) {
		return repository.findById(id.value()).map(mapper::toDomain);
	}

	@Override
	public List<Order> findByCustomer(CustomerId customer) {
		return repository.findByCustomerIdOrderByPlacedAtDesc(customer.value()).stream()
				.map(mapper::toDomain)
				.toList();
	}
}
