package com.example.platform.avro;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import com.example.platform.events.IntegrationEvent;
import com.example.platform.events.catalog.ProductDiscontinued;
import com.example.platform.events.catalog.ProductPriceChanged;
import com.example.platform.events.catalog.ProductRegistered;
import com.example.platform.events.inventory.StockReservationFailed;
import com.example.platform.events.inventory.StockReserved;
import com.example.platform.events.orders.OrderCancelled;
import com.example.platform.events.orders.OrderCompleted;
import com.example.platform.events.orders.OrderConfirmed;
import com.example.platform.events.orders.OrderPlaced;
import com.example.platform.events.orders.OrderRejected;
import com.example.platform.events.orders.OrderedItem;

/**
 * Translates between the integration event records of shop-event-contracts (what the services' code uses) and the
 * classes generated from the Avro schemas (what travels over Kafka).
 * <p>
 * A new event type needs a schema in {@code src/main/avro}, a case in both directions here, and its subject in
 * {@code docker/kafka/kafka-init.sh}.
 */
public final class AvroEventMapper {

	/** Scale of every {@code decimal} field in the schemas. */
	static final int MONEY_SCALE = 4;

	private AvroEventMapper() {}

	/**
	 * @throws IllegalArgumentException for an event type that has no schema yet
	 */
	public static Object toAvro(IntegrationEvent event) {

		return switch (event) {

			case ProductRegistered e -> new com.example.platform.events.avro.catalog.ProductRegistered(e.eventId(),
					micros(e.occurredAt()), e.productId(), e.sku(), e.name(), money(e.price()), e.currency());
			case ProductPriceChanged e -> new com.example.platform.events.avro.catalog.ProductPriceChanged(e.eventId(),
					micros(e.occurredAt()), e.productId(), money(e.price()), e.currency());
			case ProductDiscontinued e -> new com.example.platform.events.avro.catalog.ProductDiscontinued(e.eventId(),
					micros(e.occurredAt()), e.productId());

			case OrderPlaced e -> new com.example.platform.events.avro.orders.OrderPlaced(e.eventId(),
					micros(e.occurredAt()), e.orderId(), e.customerId(),
					e.items().stream()
							.map(it -> new com.example.platform.events.avro.orders.OrderPlacedItem(it.productId(),
									it.quantity()))
							.toList(),
					money(e.total()), e.currency());
			case OrderConfirmed e -> new com.example.platform.events.avro.orders.OrderConfirmed(e.eventId(),
					micros(e.occurredAt()), e.orderId());
			case OrderRejected e -> new com.example.platform.events.avro.orders.OrderRejected(e.eventId(),
					micros(e.occurredAt()), e.orderId(), e.reason());
			case OrderCancelled e -> new com.example.platform.events.avro.orders.OrderCancelled(e.eventId(),
					micros(e.occurredAt()), e.orderId(),
					e.items().stream()
							.map(it -> new com.example.platform.events.avro.orders.OrderCancelledItem(it.productId(),
									it.quantity()))
							.toList(),
					e.reason());
			case OrderCompleted e -> new com.example.platform.events.avro.orders.OrderCompleted(e.eventId(),
					micros(e.occurredAt()), e.orderId());

			case StockReserved e -> new com.example.platform.events.avro.inventory.StockReserved(e.eventId(),
					micros(e.occurredAt()), e.orderId());
			case StockReservationFailed e -> new com.example.platform.events.avro.inventory.StockReservationFailed(
					e.eventId(), micros(e.occurredAt()), e.orderId(),
					e.shortages().stream()
							.map(it -> new com.example.platform.events.avro.inventory.Shortage(it.productId(),
									it.requested(), it.available()))
							.toList());

			default -> throw new IllegalArgumentException(
					"No Avro schema for " + event.getClass().getName() + "; add one to shop-event-avro");
		};
	}

	/**
	 * Returns the contract record for a generated Avro class. Anything else (e.g. a generic record of an event type
	 * this service does not know yet) is returned unchanged, so a listener's default handler can ignore it.
	 */
	public static Object fromAvro(Object avro) {

		return switch (avro) {

			case com.example.platform.events.avro.catalog.ProductRegistered e -> new ProductRegistered(e.getEventId(),
					e.getOccurredAt(), e.getProductId(), text(e.getSku()), text(e.getName()), e.getPrice(), text(e.getCurrency()));
			case com.example.platform.events.avro.catalog.ProductPriceChanged e -> new ProductPriceChanged(
					e.getEventId(), e.getOccurredAt(), e.getProductId(), e.getPrice(), text(e.getCurrency()));
			case com.example.platform.events.avro.catalog.ProductDiscontinued e -> new ProductDiscontinued(
					e.getEventId(), e.getOccurredAt(), e.getProductId());

			case com.example.platform.events.avro.orders.OrderPlaced e -> new OrderPlaced(e.getEventId(),
					e.getOccurredAt(), e.getOrderId(), text(e.getCustomerId()),
					e.getItems().stream().map(it -> new OrderedItem(it.getProductId(), it.getQuantity())).toList(),
					e.getTotal(), text(e.getCurrency()));
			case com.example.platform.events.avro.orders.OrderConfirmed e -> new OrderConfirmed(e.getEventId(),
					e.getOccurredAt(), e.getOrderId());
			case com.example.platform.events.avro.orders.OrderRejected e -> new OrderRejected(e.getEventId(),
					e.getOccurredAt(), e.getOrderId(), text(e.getReason()));
			case com.example.platform.events.avro.orders.OrderCancelled e -> new OrderCancelled(e.getEventId(),
					e.getOccurredAt(), e.getOrderId(),
					e.getItems().stream().map(it -> new OrderedItem(it.getProductId(), it.getQuantity())).toList(),
					text(e.getReason()));
			case com.example.platform.events.avro.orders.OrderCompleted e -> new OrderCompleted(e.getEventId(),
					e.getOccurredAt(), e.getOrderId());

			case com.example.platform.events.avro.inventory.StockReserved e -> new StockReserved(e.getEventId(),
					e.getOccurredAt(), e.getOrderId());
			case com.example.platform.events.avro.inventory.StockReservationFailed e -> new StockReservationFailed(
					e.getEventId(), e.getOccurredAt(), e.getOrderId(),
					e.getShortages().stream()
							.map(it -> new StockReservationFailed.Shortage(it.getProductId(), it.getRequested(),
									it.getAvailable()))
							.toList());

			default -> avro;
		};
	}

	/** Avro reads strings as {@code CharSequence} (Utf8); the contracts use {@code String}. */
	private static String text(CharSequence value) {
		return value == null ? null : value.toString();
	}

	/** The schemas carry {@code timestamp-micros}; finer precision would not survive the round trip. */
	private static Instant micros(Instant instant) {
		return instant.truncatedTo(ChronoUnit.MICROS);
	}

	/** Avro decimals have a fixed scale. Amounts with more than 4 decimals are rejected rather than rounded. */
	private static BigDecimal money(BigDecimal amount) {
		return amount.setScale(MONEY_SCALE, RoundingMode.UNNECESSARY);
	}
}
