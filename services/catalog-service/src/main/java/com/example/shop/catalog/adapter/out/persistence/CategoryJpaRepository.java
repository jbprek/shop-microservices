package com.example.shop.catalog.adapter.out.persistence;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;

import com.example.shop.catalog.adapter.out.persistence.entity.CategoryEntity;

interface CategoryJpaRepository extends JpaRepository<CategoryEntity, UUID> {

	boolean existsByParentIdAndNameIgnoreCase(UUID parentId, String name);

	boolean existsByParentIdIsNullAndNameIgnoreCase(String name);

	List<CategoryEntity> findByParentId(UUID parentId, Sort sort);

	boolean existsByParentId(UUID parentId);
}
