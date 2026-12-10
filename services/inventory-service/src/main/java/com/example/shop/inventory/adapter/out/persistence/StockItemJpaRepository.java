package com.example.shop.inventory.adapter.out.persistence;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

interface StockItemJpaRepository extends JpaRepository<StockItemEntity, UUID> {}
