package com.example.shop.orders.port.in;

import java.util.List;
import java.util.UUID;

import com.example.platform.kernel.Page;
import com.example.platform.kernel.PageRequest;

import com.example.shop.orders.port.in.dto.OrderSearch;
import com.example.shop.orders.port.in.dto.OrderView;
import com.example.shop.orders.port.in.dto.PlaceOrderCommand;

/**
 * Use cases of the order context.
 */
public interface OrderManagement {

	OrderView place(PlaceOrderCommand command);

	OrderView cancel(UUID orderId, String reason);

	OrderView complete(UUID orderId);

	OrderView get(UUID orderId);

	List<OrderView> findByCustomer(String customerId);

	/**
	 * Every customer's orders matching the filter, newest first. For staff.
	 *
	 * @throws IllegalArgumentException if the status is not an order status
	 */
	Page<OrderView> search(OrderSearch search, PageRequest page);
}
