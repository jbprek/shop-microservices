package com.example.shop.catalog.adapter.out.persistence;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.shop.catalog.adapter.out.persistence.entity.ProductEntity;

interface ProductJpaRepository extends JpaRepository<ProductEntity, UUID> {

	boolean existsBySku(String sku);
}
