package com.example.shop.inventory.application;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;

import com.example.platform.kernel.DomainException;
import com.example.shop.inventory.domain.StockItemNotFoundException;
import com.example.shop.inventory.port.in.InventoryManagement;
import com.example.shop.inventory.port.in.StockImport;
import com.example.shop.inventory.port.in.dto.ImportIssue;
import com.example.shop.inventory.port.in.dto.ImportIssue.Severity;
import com.example.shop.inventory.port.in.dto.ImportReport;
import com.example.shop.inventory.port.in.dto.StockImportRow;

/**
 * Applies a stock import row by row through {@link InventoryManagement#recount}. Deliberately not transactional:
 * each row runs in its own transaction, so one bad row neither rolls back nor blocks the rest (docs/adr/0019).
 */
@Service
class StockImportService implements StockImport {

	private static final Logger log = LoggerFactory.getLogger(StockImportService.class);

	/** A recount that collides with a concurrent reservation of the same product is simply tried again. */
	private static final int ATTEMPTS = 3;

	private final InventoryManagement inventory;

	StockImportService(InventoryManagement inventory) {
		this.inventory = inventory;
	}

	@Override
	public ImportReport importStock(List<StockImportRow> rows) {

		int applied = 0, unchanged = 0, pending = 0, failed = 0;
		var issues = new ArrayList<ImportIssue>();

		for (var row : rows) {
			try {
				if (recount(row)) {
					applied++;
				} else {
					unchanged++;
				}
			} catch (StockItemNotFoundException ex) {
				pending++;
				issues.add(new ImportIssue(row.row(), row.sku(), Severity.PENDING, ex.getMessage()));
			} catch (IllegalArgumentException | DomainException | OptimisticLockingFailureException ex) {
				failed++;
				issues.add(new ImportIssue(row.row(), row.sku(), Severity.ERROR, ex.getMessage()));
			}
		}

		var report = new ImportReport(rows.size(), applied, unchanged, pending, failed, List.copyOf(issues));

		log.info("Imported stock: {} rows, {} applied, {} unchanged, {} pending, {} failed", report.rows(),
				report.applied(), report.unchanged(), report.pending(), report.failed());

		return report;
	}

	/** @return whether stock on hand changed */
	private boolean recount(StockImportRow row) {

		var sku = Skus.normalize(row.sku());

		if (sku == null) {
			throw new IllegalArgumentException("SKU is required");
		}

		var counted = quantity(row.onHand());

		for (var attempt = 1;; attempt++) {
			try {
				var before = inventory.findBySku(sku).map(view -> view.onHand())
						.orElseThrow(() -> new StockItemNotFoundException(sku));

				return inventory.recount(sku, counted).onHand() != before;
			} catch (OptimisticLockingFailureException ex) {
				if (attempt == ATTEMPTS) {
					throw ex;
				}
			}
		}
	}

	private static int quantity(String value) {

		if (value == null || value.isBlank()) {
			throw new IllegalArgumentException("onHand is required");
		}

		int quantity;

		try {
			quantity = Integer.parseInt(value.strip());
		} catch (NumberFormatException ex) {
			throw new IllegalArgumentException("Invalid onHand '%s'".formatted(value));
		}

		// Checked here too, not only by the domain: a bad value is an error even for a SKU that is still pending
		if (quantity < 0) {
			throw new IllegalArgumentException("onHand must not be negative but was " + quantity);
		}

		return quantity;
	}
}
