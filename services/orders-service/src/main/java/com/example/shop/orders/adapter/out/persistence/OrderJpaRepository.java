package com.example.shop.orders.adapter.out.persistence;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

interface OrderJpaRepository extends JpaRepository<OrderEntity, UUID> {

	List<OrderEntity> findByCustomerIdOrderByPlacedAtDesc(String customerId);
}
