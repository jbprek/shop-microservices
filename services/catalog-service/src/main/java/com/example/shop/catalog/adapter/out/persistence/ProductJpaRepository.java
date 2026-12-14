package com.example.shop.catalog.adapter.out.persistence;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.shop.catalog.adapter.out.persistence.entity.ProductEntity;

interface ProductJpaRepository extends JpaRepository<ProductEntity, UUID> {

	boolean existsBySku(String sku);

	boolean existsByCategoryId(UUID categoryId);

	List<ProductEntity> findByCategoryIdIn(Collection<UUID> categoryIds);
}
