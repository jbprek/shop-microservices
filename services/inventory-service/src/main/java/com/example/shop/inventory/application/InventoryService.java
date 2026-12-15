package com.example.shop.inventory.application;

import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.shop.inventory.domain.StockAllocation;
import com.example.shop.inventory.domain.StockItem;
import com.example.shop.inventory.domain.StockItemId;
import com.example.shop.inventory.domain.StockItemNotFoundException;
import com.example.shop.inventory.port.in.InventoryManagement;
import com.example.shop.inventory.port.in.dto.StockRequest;
import com.example.shop.inventory.port.in.dto.StockView;
import com.example.shop.inventory.port.out.StockItems;

@Service
@Transactional
class InventoryService implements InventoryManagement {

	private static final Logger log = LoggerFactory.getLogger(InventoryService.class);

	private final StockItems stockItems;
	private final ApplicationEventPublisher events;
	private final Clock clock;
	private final StockViewMapper views;

	InventoryService(StockItems stockItems, ApplicationEventPublisher events, Clock clock, StockViewMapper views) {
		this.stockItems = stockItems;
		this.events = events;
		this.clock = clock;
		this.views = views;
	}

	@Override
	public void startTracking(UUID productId, String sku) {

		var id = new StockItemId(productId);

		if (stockItems.findById(id).isEmpty()) {
			stockItems.save(StockItem.track(id, Skus.normalize(sku)));
			log.debug("Started tracking stock for product {}", productId);
		}
	}

	@Override
	public StockView receive(UUID productId, int quantity) {

		var id = new StockItemId(productId);
		var item = stockItems.findById(id).orElseThrow(() -> new StockItemNotFoundException(id));

		item.receive(quantity);
		stockItems.save(item);

		return views.toView(item);
	}

	/**
	 * Inventory's step of the reservation saga. Touches several stock items in one local transaction (see
	 * docs/adr/0006) and always answers with exactly one event, which the outbox delivers to Kafka.
	 */
	@Override
	public void reserve(UUID orderId, List<StockRequest> requests) {

		var lines = requests.stream()
				.map(it -> new StockAllocation.Line(load(it.productId()), it.quantity()))
				.toList();

		var outcome = StockAllocation.allocate(orderId, lines, clock.instant());

		if (outcome.reserved()) {
			lines.forEach(it -> stockItems.save(it.item()));
		}

		log.info("Reservation for order {}: {}", orderId, outcome.reserved() ? "reserved" : "failed");
		events.publishEvent(outcome.event());
	}

	@Override
	public void release(UUID orderId, List<UUID> productIds) {

		for (var productId : productIds) {
			stockItems.findById(new StockItemId(productId)).ifPresent(item -> {
				item.release(orderId);
				stockItems.save(item);
			});
		}
	}

	@Override
	public StockView recount(String sku, int onHand) {

		var normalized = Skus.normalize(sku);
		var item = stockItems.findBySku(normalized).orElseThrow(() -> new StockItemNotFoundException(normalized));

		if (item.recount(onHand)) {
			stockItems.save(item);
		}

		return views.toView(item);
	}

	@Override
	@Transactional(readOnly = true)
	public Optional<StockView> findBySku(String sku) {
		return stockItems.findBySku(Skus.normalize(sku)).map(views::toView);
	}

	@Override
	@Transactional(readOnly = true)
	public Optional<StockView> find(UUID productId) {
		return stockItems.findById(new StockItemId(productId)).map(views::toView);
	}

	@Override
	@Transactional(readOnly = true)
	public List<StockView> findAll() {
		return stockItems.findAll().stream().map(views::toView).toList();
	}

	/**
	 * Unknown products are treated as "no stock" so the order is rejected rather than the event failing.
	 */
	private StockItem load(UUID productId) {

		var id = new StockItemId(productId);

		return stockItems.findById(id).orElseGet(() -> StockItem.track(id));
	}

}
