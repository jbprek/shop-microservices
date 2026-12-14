package com.example.shop.catalog.adapter.out.persistence;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

import com.example.shop.catalog.adapter.out.persistence.entity.CategoryEntity;
import com.example.shop.catalog.domain.Category;
import com.example.shop.catalog.domain.CategoryId;
import com.example.shop.catalog.port.out.Categories;

/**
 * Implements the {@link Categories} repository port with Spring Data JPA.
 */
@Component
class JpaCategories implements Categories {

	private static final Sort BY_NAME = Sort.by("name");

	private final CategoryJpaRepository repository;
	private final CategoryEntityMapper mapper;

	JpaCategories(CategoryJpaRepository repository, CategoryEntityMapper mapper) {
		this.repository = repository;
		this.mapper = mapper;
	}

	@Override
	public Category save(Category category) {

		var entity = repository.findById(category.getId().value())
				.orElseGet(() -> new CategoryEntity(category.getId().value()));

		mapper.copyState(category, entity);

		repository.save(entity);

		return category;
	}

	@Override
	public Optional<Category> findById(CategoryId id) {
		return repository.findById(id.value()).map(mapper::toDomain);
	}

	@Override
	public boolean existsByParentAndName(CategoryId parentId, String name) {
		return parentId == null
				? repository.existsByParentIdIsNullAndNameIgnoreCase(name)
				: repository.existsByParentIdAndNameIgnoreCase(parentId.value(), name);
	}

	@Override
	public List<Category> findByParent(CategoryId parentId) {
		return repository.findByParentId(parentId.value(), BY_NAME).stream().map(mapper::toDomain).toList();
	}

	@Override
	public boolean hasChildren(CategoryId id) {
		return repository.existsByParentId(id.value());
	}

	@Override
	public List<Category> findAll() {
		return repository.findAll(BY_NAME).stream().map(mapper::toDomain).toList();
	}
}
