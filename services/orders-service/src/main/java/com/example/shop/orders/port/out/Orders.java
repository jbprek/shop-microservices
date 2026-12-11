package com.example.shop.orders.port.out;

import java.util.List;
import java.util.Optional;

import org.jmolecules.ddd.annotation.Repository;

import com.example.shop.orders.domain.CustomerId;
import com.example.shop.orders.domain.Order;
import com.example.shop.orders.domain.OrderId;

/**
 * Repository of {@link Order} aggregates.
 */
@Repository
public interface Orders {

	Order save(Order order);

	Optional<Order> findById(OrderId id);

	List<Order> findByCustomer(CustomerId customer);
}
