package com.example.shop.orders.adapter.out.persistence;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import com.example.shop.orders.adapter.out.persistence.entity.OrderEntity;

interface OrderJpaRepository extends JpaRepository<OrderEntity, UUID>, JpaSpecificationExecutor<OrderEntity> {

	List<OrderEntity> findByCustomerIdOrderByPlacedAtDesc(String customerId);
}
