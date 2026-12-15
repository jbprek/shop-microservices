package com.example.shop.catalog.application;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;

import com.example.platform.kernel.DomainException;
import com.example.platform.kernel.ResourceNotFoundException;
import com.example.shop.catalog.port.in.CatalogImport;
import com.example.shop.catalog.port.in.CategoryManagement;
import com.example.shop.catalog.port.in.ProductManagement;
import com.example.shop.catalog.port.in.dto.CategoryImportRow;
import com.example.shop.catalog.port.in.dto.ChangePriceCommand;
import com.example.shop.catalog.port.in.dto.ImportReport;
import com.example.shop.catalog.port.in.dto.ProductImportRow;
import com.example.shop.catalog.port.in.dto.ProductView;
import com.example.shop.catalog.port.in.dto.RegisterProductCommand;

/**
 * Applies imports row by row through the regular use cases. Deliberately not transactional: each use case call runs
 * in its own transaction and publishes its own events, so one bad row neither rolls back nor blocks the rest, and a
 * large file never holds one long transaction (docs/adr/0019).
 */
@Service
class CatalogImportService implements CatalogImport {

	private static final Logger log = LoggerFactory.getLogger(CatalogImportService.class);

	private static final String ACTIVE = "ACTIVE";
	private static final String DISCONTINUED = "DISCONTINUED";

	private final CategoryManagement categories;
	private final ProductManagement products;

	CatalogImportService(CategoryManagement categories, ProductManagement products) {
		this.categories = categories;
		this.products = products;
	}

	@Override
	public ImportReport importCategories(List<CategoryImportRow> rows) {

		var report = new ImportReportBuilder();
		var index = new CategoryPathIndex(categories);

		for (var row : rows) {
			try {
				var created = index.ensure(CategoryPathIndex.segments(row.path()));

				if (created.isEmpty()) {
					report.unchanged();
				} else {
					report.applied();
				}
			} catch (IllegalArgumentException | DomainException | ResourceNotFoundException
					| OptimisticLockingFailureException ex) {
				report.failed(row.row(), row.path(), ex.getMessage());
			}
		}

		return logged("categories", report.build());
	}

	@Override
	public ImportReport importProducts(List<ProductImportRow> rows) {

		var report = new ImportReportBuilder();
		var index = new CategoryPathIndex(categories);

		for (var row : rows) {
			try {
				importProduct(row, index, report);
			} catch (IllegalArgumentException | DomainException | ResourceNotFoundException
					| OptimisticLockingFailureException ex) {
				report.failed(row.row(), row.sku(), ex.getMessage());
			}
		}

		return logged("products", report.build());
	}

	private void importProduct(ProductImportRow row, CategoryPathIndex index, ImportReportBuilder report) {

		var status = status(row.status());
		var price = price(row.price());
		var existing = products.findBySku(required(row.sku(), "SKU"));

		if (existing.isEmpty()) {
			register(row, status, price, index);
			report.applied();
			return;
		}

		var product = existing.get();
		var changed = false;
		var priceDiffers = product.price().compareTo(price) != 0
				|| !product.currency().equalsIgnoreCase(required(row.currency(), "Currency").strip());

		if (DISCONTINUED.equals(product.status())) {

			if (ACTIVE.equals(status)) {
				throw new DomainException("Product %s is discontinued and cannot be reactivated".formatted(product.sku()));
			}

			if (priceDiffers) {
				report.warning(row.row(), row.sku(), "Price of discontinued product not changed");
			}
		} else {

			if (priceDiffers) {
				products.changePrice(new ChangePriceCommand(product.id(), price, row.currency().strip()));
				changed = true;
			}

			if (DISCONTINUED.equals(status)) {
				products.discontinue(product.id());
				changed = true;
			}
		}

		warnAboutUnsupportedChanges(row, product, report);

		if (changed) {
			report.applied();
		} else {
			report.unchanged();
		}
	}

	private void register(ProductImportRow row, String status, BigDecimal price, CategoryPathIndex index) {

		var category = index.find(CategoryPathIndex.segments(row.category()))
				.orElseThrow(() -> new IllegalArgumentException(
						"Unknown category '%s'; import it with the categories first".formatted(row.category())));

		var product = products.register(new RegisterProductCommand(row.sku(), row.name(), price,
				required(row.currency(), "Currency").strip(), category, row.imageUrl(), row.description()));

		if (DISCONTINUED.equals(status)) {
			products.discontinue(product.id());
		}
	}

	/** Name, description, image and category of an existing product have no use case (and no event) to change them. */
	private static void warnAboutUnsupportedChanges(ProductImportRow row, ProductView product,
			ImportReportBuilder report) {

		var ignored = new ArrayList<String>();

		if (!Objects.equals(text(row.name()), product.name())) {
			ignored.add("name");
		}

		if (!Objects.equals(text(row.description()), product.description())) {
			ignored.add("description");
		}

		if (!Objects.equals(text(row.imageUrl()), product.imageUrl())) {
			ignored.add("imageUrl");
		}

		if (!sameCategory(row.category(), product.categoryPathName())) {
			ignored.add("category");
		}

		if (!ignored.isEmpty()) {
			report.warning(row.row(), row.sku(),
					"Changes to %s of an existing product are not supported and were ignored"
							.formatted(String.join(", ", ignored)));
		}
	}

	private static boolean sameCategory(String path, String currentPath) {

		if (currentPath == null) {
			return false;
		}

		var wanted = CategoryPathIndex.segments(path).stream().map(s -> s.toLowerCase(Locale.ROOT)).toList();
		var current = CategoryPathIndex.segments(currentPath).stream().map(s -> s.toLowerCase(Locale.ROOT)).toList();

		return wanted.equals(current);
	}

	private static String status(String value) {

		if (value == null || value.isBlank()) {
			return ACTIVE;
		}

		var status = value.strip().toUpperCase(Locale.ROOT);

		if (!ACTIVE.equals(status) && !DISCONTINUED.equals(status)) {
			throw new IllegalArgumentException(
					"Invalid status '%s', expected %s or %s".formatted(value, ACTIVE, DISCONTINUED));
		}

		return status;
	}

	private static BigDecimal price(String value) {

		try {
			return new BigDecimal(required(value, "Price").strip());
		} catch (NumberFormatException ex) {
			throw new IllegalArgumentException("Invalid price '%s'".formatted(value));
		}
	}

	private static String required(String value, String what) {

		if (value == null || value.isBlank()) {
			throw new IllegalArgumentException(what + " is required");
		}

		return value;
	}

	/** Blank counts as absent, as in the domain model. */
	private static String text(String value) {
		return value == null || value.isBlank() ? null : value.strip();
	}

	private static ImportReport logged(String kind, ImportReport report) {

		log.info("Imported {}: {} rows, {} applied, {} unchanged, {} failed", kind, report.rows(), report.applied(),
				report.unchanged(), report.failed());

		return report;
	}
}
