package com.example.shop.catalog.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.shop.catalog.port.in.CatalogImport;
import com.example.shop.catalog.port.in.dto.CategoryImportRow;
import com.example.shop.catalog.port.in.dto.ImportReport;
import com.example.shop.catalog.port.in.dto.ProductImportRow;

/**
 * CSV import of categories and products, for the initial load and later batch updates (docs/adr/0019). Used by
 * {@code scripts/import-data.sh}, e.g. {@code curl --data-binary @products.csv -H 'Content-Type: text/csv' ...}.
 */
@Tag(name = "Import", description = "Bulk import of categories and products from CSV (idempotent upserts)")
@SecurityRequirement(name = OpenApiConfiguration.BEARER_JWT)
@RestController
@RequestMapping("/api/imports")
class ImportController {

	private static final String TEXT_CSV = "text/csv";

	private final CatalogImport imports;

	ImportController(CatalogImport imports) {
		this.imports = imports;
	}

	@Operation(summary = "Import categories",
			description = "Column `path`, e.g. `Hardware > Peripherals > Mouse`. Creates the missing categories of "
					+ "each path. Rejected rows are listed in the report; the others are applied.")
	@io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(mediaType = TEXT_CSV,
			examples = @ExampleObject("path\nHardware > Peripherals > Mouse\nHome > Kitchen > Mugs\n")))
	@ApiErrorResponses.BadRequest
	@PostMapping(path = "/categories", consumes = TEXT_CSV)
	ImportReport categories(@RequestBody(required = false) String csv) {

		var rows = CsvTable.read(csv, Set.of("path"));

		return imports.importCategories(numbered(rows, (row, values) -> new CategoryImportRow(row, values.get("path"))));
	}

	@Operation(summary = "Import products",
			description = "Columns `sku,name,price,currency,category` and optionally `imageUrl,description,status` "
					+ "(`ACTIVE` or `DISCONTINUED`). Upsert by SKU: registers new products, changes the price or "
					+ "discontinues existing ones and publishes the same events as the REST calls. Other changes of an "
					+ "existing product are reported as warnings and ignored. Import the categories first.")
	@io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(mediaType = TEXT_CSV,
			examples = @ExampleObject("sku,name,price,currency,category,imageUrl,description,status\n"
					+ "MOUSE-001,Wireless mouse,24.90,EUR,Hardware > Peripherals > Mouse,,\"2.4 GHz, 3 buttons\","
					+ "ACTIVE\n")))
	@ApiErrorResponses.BadRequest
	@PostMapping(path = "/products", consumes = TEXT_CSV)
	ImportReport products(@RequestBody(required = false) String csv) {

		var rows = CsvTable.read(csv, Set.of("sku", "name", "price", "currency", "category"));

		return imports.importProducts(numbered(rows, (row, values) -> new ProductImportRow(row, values.get("sku"),
				values.get("name"), values.get("price"), values.get("currency"), values.get("category"),
				values.get("imageurl"), values.get("description"), values.get("status"))));
	}

	private static <T> List<T> numbered(List<Map<String, String>> rows, RowMapper<T> mapper) {
		return IntStream.range(0, rows.size()).mapToObj(i -> mapper.map(i + 1, rows.get(i))).toList();
	}

	@FunctionalInterface
	private interface RowMapper<T> {
		T map(int row, Map<String, String> values);
	}
}
