package com.example.shop.catalog.port.in;

import java.util.List;

import com.example.shop.catalog.port.in.dto.CategoryImportRow;
import com.example.shop.catalog.port.in.dto.ImportReport;
import com.example.shop.catalog.port.in.dto.ProductImportRow;

/**
 * Bulk import for the initial load and later batch updates (docs/adr/0019).
 * <p>
 * Idempotent: rows are upserts, so importing the same rows again changes nothing. Each row is applied in its own
 * transaction through the regular use cases, so every change publishes its event exactly as a REST call would; a
 * failing row is reported and does not stop the others.
 */
public interface CatalogImport {

	/** Creates the missing categories of each path; existing ones are kept. */
	ImportReport importCategories(List<CategoryImportRow> rows);

	/**
	 * Upsert by SKU: an unknown SKU registers the product; for a known SKU, a different price changes the price and
	 * {@code DISCONTINUED} discontinues it. Other changed values of a known product are reported as warnings and not
	 * applied: the catalog has no use case (and no event) for them.
	 */
	ImportReport importProducts(List<ProductImportRow> rows);
}
