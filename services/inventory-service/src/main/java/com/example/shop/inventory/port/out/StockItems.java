package com.example.shop.inventory.port.out;

import java.util.List;
import java.util.Optional;

import org.jmolecules.ddd.types.Repository;

import com.example.shop.inventory.domain.StockItem;
import com.example.shop.inventory.domain.StockItemId;

public interface StockItems extends Repository<StockItem, StockItemId> {

	StockItem save(StockItem item);

	Optional<StockItem> findById(StockItemId id);

	List<StockItem> findAll();
}
