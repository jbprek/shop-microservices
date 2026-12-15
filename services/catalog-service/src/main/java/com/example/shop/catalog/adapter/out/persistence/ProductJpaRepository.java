package com.example.shop.catalog.adapter.out.persistence;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.example.shop.catalog.adapter.out.persistence.entity.ProductEntity;

interface ProductJpaRepository extends JpaRepository<ProductEntity, UUID> {

	boolean existsBySku(String sku);

	Optional<ProductEntity> findBySku(String sku);

	boolean existsByCategoryId(UUID categoryId);

	Page<ProductEntity> findByCategoryIdIn(Collection<UUID> categoryIds, Pageable pageable);
}
