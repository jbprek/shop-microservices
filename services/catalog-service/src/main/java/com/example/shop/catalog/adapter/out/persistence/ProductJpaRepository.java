package com.example.shop.catalog.adapter.out.persistence;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.shop.catalog.adapter.out.persistence.entity.ProductEntity;

interface ProductJpaRepository extends JpaRepository<ProductEntity, UUID> {

	boolean existsBySku(String sku);

	List<ProductEntity> findByCategoryId(UUID categoryId);

	List<ProductEntity> findBySubcategoryId(UUID subcategoryId);
}
