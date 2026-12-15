package com.example.shop.inventory.adapter.out.persistence;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.shop.inventory.adapter.out.persistence.entity.StockItemEntity;

interface StockItemJpaRepository extends JpaRepository<StockItemEntity, UUID> {

	Optional<StockItemEntity> findBySku(String sku);
}
