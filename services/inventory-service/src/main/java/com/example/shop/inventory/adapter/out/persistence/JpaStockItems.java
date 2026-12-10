package com.example.shop.inventory.adapter.out.persistence;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.example.shop.inventory.domain.StockItem;
import com.example.shop.inventory.domain.StockItemId;
import com.example.shop.inventory.port.out.StockItems;

@Component
class JpaStockItems implements StockItems {

	private final StockItemJpaRepository repository;

	JpaStockItems(StockItemJpaRepository repository) {
		this.repository = repository;
	}

	@Override
	public StockItem save(StockItem item) {

		var entity = repository.findById(item.getId().productId())
				.orElseGet(() -> new StockItemEntity(item.getId().productId()));

		entity.setOnHand(item.onHand());
		entity.replaceReservations(item.reservations());

		repository.save(entity);

		return item;
	}

	@Override
	public Optional<StockItem> findById(StockItemId id) {
		return repository.findById(id.productId()).map(JpaStockItems::toDomain);
	}

	@Override
	public List<StockItem> findAll() {
		return repository.findAll().stream().map(JpaStockItems::toDomain).toList();
	}

	private static StockItem toDomain(StockItemEntity entity) {
		return StockItem.restore(new StockItemId(entity.getProductId()), entity.getOnHand(), entity.getReservations());
	}
}
