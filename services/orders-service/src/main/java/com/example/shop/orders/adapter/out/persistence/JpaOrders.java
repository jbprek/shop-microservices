package com.example.shop.orders.adapter.out.persistence;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

import com.example.platform.kernel.Page;
import com.example.platform.kernel.PageRequest;
import com.example.shop.orders.adapter.out.persistence.entity.OrderEntity;

import com.example.shop.orders.domain.CustomerId;
import com.example.shop.orders.domain.Order;
import com.example.shop.orders.domain.OrderId;
import com.example.shop.orders.domain.OrderStatus;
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

	/** Newest first; the id as last key keeps the order total, so no order appears on two pages or on none. */
	private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("placedAt"), Sort.Order.asc("id"));

	@Override
	public Page<Order> search(OrderStatus status, String customerNamePart, PageRequest page) {

		Specification<OrderEntity> filter = Specification.unrestricted();

		if (status != null) {
			filter = filter.and((order, query, cb) -> cb.equal(order.get("status"), status.name()));
		}
		if (customerNamePart != null) {
			var pattern = "%" + customerNamePart.toLowerCase(Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%")
					.replace("_", "\\_") + "%";
			filter = filter.and((order, query, cb) -> cb.like(cb.lower(order.get("customerName")), pattern, '\\'));
		}

		var result = repository.findAll(filter,
				org.springframework.data.domain.PageRequest.of(page.page(), page.size(), NEWEST_FIRST));

		return Page.of(result.map(mapper::toDomain).getContent(), page, result.getTotalElements());
	}
}
