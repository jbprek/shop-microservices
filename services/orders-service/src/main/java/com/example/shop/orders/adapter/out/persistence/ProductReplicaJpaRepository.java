package com.example.shop.orders.adapter.out.persistence;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.shop.orders.adapter.out.persistence.entity.ProductReplicaEntity;

interface ProductReplicaJpaRepository extends JpaRepository<ProductReplicaEntity, UUID> {}
