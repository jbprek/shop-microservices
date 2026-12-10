package com.example.shop.orders.adapter.out.persistence;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

interface ProductReplicaJpaRepository extends JpaRepository<ProductReplicaEntity, UUID> {}
