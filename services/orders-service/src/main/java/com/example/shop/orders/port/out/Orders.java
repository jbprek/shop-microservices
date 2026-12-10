package com.example.shop.orders.port.out;

import java.util.List;
import java.util.Optional;

import org.jmolecules.ddd.types.Repository;

import com.example.shop.orders.domain.CustomerId;
import com.example.shop.orders.domain.Order;
import com.example.shop.orders.domain.OrderId;

/**
 * Repository of {@link Order} aggregates.
 */
public interface Orders extends Repository<Order, OrderId> {

	Order save(Order order);

	Optional<Order> findById(OrderId id);

	List<Order> findByCustomer(CustomerId customer);
}
