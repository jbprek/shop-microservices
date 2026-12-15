package com.example.shop.inventory.port.out;

import java.util.List;
import java.util.Optional;

import org.jmolecules.ddd.annotation.Repository;

import com.example.shop.inventory.domain.StockItem;
import com.example.shop.inventory.domain.StockItemId;

@Repository
public interface StockItems {

	StockItem save(StockItem item);

	Optional<StockItem> findById(StockItemId id);

	Optional<StockItem> findBySku(String sku);

	List<StockItem> findAll();
}
