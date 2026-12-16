package com.example.shop.orders.port.out;

import java.util.List;
import java.util.Optional;

import org.jmolecules.ddd.annotation.Repository;

import com.example.platform.kernel.Page;
import com.example.platform.kernel.PageRequest;

import com.example.shop.orders.domain.CustomerId;
import com.example.shop.orders.domain.Order;
import com.example.shop.orders.domain.OrderId;
import com.example.shop.orders.domain.OrderStatus;

/**
 * Repository of {@link Order} aggregates.
 */
@Repository
public interface Orders {

	Order save(Order order);

	Optional<Order> findById(OrderId id);

	List<Order> findByCustomer(CustomerId customer);

	/**
	 * Orders newest first.
	 *
	 * @param status only orders in this status; {@code null}: any
	 * @param customerNamePart only orders whose customer name contains this, ignoring case; {@code null}: any
	 */
	Page<Order> search(OrderStatus status, String customerNamePart, PageRequest page);
}
