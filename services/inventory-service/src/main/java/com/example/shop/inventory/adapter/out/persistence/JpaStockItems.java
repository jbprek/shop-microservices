package com.example.shop.inventory.adapter.out.persistence;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.example.shop.inventory.adapter.out.persistence.entity.StockItemEntity;
import com.example.shop.inventory.domain.StockItem;
import com.example.shop.inventory.domain.StockItemId;
import com.example.shop.inventory.port.out.StockItems;

@Component
class JpaStockItems implements StockItems {

	private final StockItemJpaRepository repository;
	private final StockItemEntityMapper mapper;

	JpaStockItems(StockItemJpaRepository repository, StockItemEntityMapper mapper) {
		this.repository = repository;
		this.mapper = mapper;
	}

	@Override
	public StockItem save(StockItem item) {

		var entity = repository.findById(item.getId().productId())
				.orElseGet(() -> new StockItemEntity(item.getId().productId()));

		mapper.copyState(item, entity);

		repository.save(entity);

		return item;
	}

	@Override
	public Optional<StockItem> findById(StockItemId id) {
		return repository.findById(id.productId()).map(mapper::toDomain);
	}

	@Override
	public Optional<StockItem> findBySku(String sku) {
		return repository.findBySku(sku).map(mapper::toDomain);
	}

	@Override
	public List<StockItem> findAll() {
		return repository.findAll().stream().map(mapper::toDomain).toList();
	}

}
