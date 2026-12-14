package com.example.shop.orders.application;

import java.math.BigDecimal;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.platform.kernel.Money;
import com.example.shop.orders.port.in.ProductCatalogSync;
import com.example.shop.orders.port.out.dto.ProductReplica;
import com.example.shop.orders.port.out.ProductReplicas;

/**
 * Maintains the local product replica. All operations are idempotent upserts, and catalog events for one product
 * arrive in order (same Kafka partition), so replaying events is safe.
 */
@Service
@Transactional
class ProductReplicaService implements ProductCatalogSync {

	private static final Logger log = LoggerFactory.getLogger(ProductReplicaService.class);

	private final ProductReplicas replicas;

	ProductReplicaService(ProductReplicas replicas) {
		this.replicas = replicas;
	}

	@Override
	public void productRegistered(UUID productId, String name, BigDecimal price, String currency) {
		replicas.save(new ProductReplica(productId, name, Money.of(price, currency), true));
	}

	@Override
	public void priceChanged(UUID productId, BigDecimal price, String currency) {

		replicas.findById(productId).ifPresentOrElse(
				it -> replicas.save(it.withPrice(Money.of(price, currency))),
				() -> log.warn("Price change for unknown product {} ignored", productId));
	}

	@Override
	public void productDiscontinued(UUID productId) {

		replicas.findById(productId).ifPresentOrElse(
				it -> replicas.save(it.discontinued()),
				() -> log.warn("Discontinuation of unknown product {} ignored", productId));
	}
}
