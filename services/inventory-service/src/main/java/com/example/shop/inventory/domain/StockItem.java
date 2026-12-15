package com.example.shop.inventory.domain;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import lombok.Getter;

import org.jmolecules.ddd.annotation.AggregateRoot;
import org.jmolecules.ddd.annotation.Identity;

import com.example.platform.kernel.DomainException;

/**
 * Aggregate root holding the stock of one product.
 * <p>
 * Invariants:
 * <ul>
 * <li>{@code onHand >= 0} and the sum of all reservations never exceeds {@code onHand}.</li>
 * <li>An order holds at most one reservation per product; reserving again for the same order is a no-op.</li>
 * <li>Releasing an unknown reservation is a no-op.</li>
 * <li>A stock count ({@link #recount}) can never drop below what is reserved.</li>
 * </ul>
 * Whether an order's reservation succeeds as a whole is decided by the {@link StockAllocation} domain service,
 * because it spans several stock items.
 */
@AggregateRoot
@Getter
public class StockItem {

	@Identity
	private final StockItemId id;
	/** The product's SKU, as registered in the catalog; {@code null} for items tracked before SKUs were kept. */
	private final String sku;
	private int onHand;
	private final Map<UUID, Integer> reservations;

	/**
	 * Reconstitutes a stock item from its persisted state, checking its invariants. Records no events: use the
	 * intention-revealing factory to create a new stock item.
	 */
	public StockItem(StockItemId id, String sku, int onHand, Map<UUID, Integer> reservations) {

		this.id = Objects.requireNonNull(id, "Id must not be null");
		this.sku = sku;
		this.onHand = onHand;
		this.reservations = new LinkedHashMap<>(reservations);

		if (onHand < 0) {
			throw new IllegalArgumentException("Stock on hand must not be negative");
		}

		if (reserved() > onHand) {
			throw new IllegalStateException("Reserved stock exceeds stock on hand for " + id);
		}
	}

	public static StockItem track(StockItemId id, String sku) {
		return new StockItem(id, sku, 0, Map.of());
	}

	/** A product inventory has not heard of: no stock, no SKU. */
	public static StockItem track(StockItemId id) {
		return track(id, null);
	}

	public void receive(int quantity) {

		if (quantity <= 0) {
			throw new IllegalArgumentException("Received quantity must be positive but was " + quantity);
		}

		onHand += quantity;
	}

	/**
	 * Sets stock on hand to a counted quantity (stock take, bulk import). Unlike {@link #receive} this is absolute, so
	 * applying the same count twice changes nothing.
	 *
	 * @return whether stock on hand changed
	 * @throws DomainException if the count is below the quantity reserved for open orders
	 */
	public boolean recount(int counted) {

		if (counted < 0) {
			throw new IllegalArgumentException("Counted stock must not be negative but was " + counted);
		}

		if (counted < reserved()) {
			throw new DomainException("Counted stock %d of %s is below the %d units reserved for open orders"
					.formatted(counted, sku == null ? id : sku, reserved()));
		}

		var changed = counted != onHand;
		onHand = counted;

		return changed;
	}

	public boolean canReserve(UUID orderId, int quantity) {
		return reservations.containsKey(orderId) || available() >= quantity;
	}

	public ReservationResult reserve(UUID orderId, int quantity) {

		Objects.requireNonNull(orderId, "Order id must not be null");

		if (quantity <= 0) {
			throw new IllegalArgumentException("Reserved quantity must be positive but was " + quantity);
		}

		if (reservations.containsKey(orderId)) {
			return ReservationResult.ALREADY_RESERVED;
		}

		if (available() < quantity) {
			return ReservationResult.INSUFFICIENT_STOCK;
		}

		reservations.put(orderId, quantity);

		return ReservationResult.RESERVED;
	}

	public void release(UUID orderId) {
		reservations.remove(orderId);
	}

	public int reserved() {
		return reservations.values().stream().mapToInt(Integer::intValue).sum();
	}

	public int available() {
		return onHand - reserved();
	}

	public Map<UUID, Integer> getReservations() {
		return Collections.unmodifiableMap(reservations);
	}
}
