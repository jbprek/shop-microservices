package com.example.shop.inventory.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

import java.util.Set;
import java.util.stream.IntStream;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.shop.inventory.port.in.StockImport;
import com.example.shop.inventory.port.in.dto.ImportReport;
import com.example.shop.inventory.port.in.dto.StockImportRow;

/**
 * CSV import of stock levels, for the initial load and later stock takes (docs/adr/0019). Run by
 * {@code scripts/import-data.sh} after the catalog import.
 */
@Tag(name = "Import", description = "Bulk import of stock levels from CSV (idempotent)")
@SecurityRequirement(name = OpenApiConfiguration.BEARER_JWT)
@RestController
@RequestMapping("/api/imports")
class ImportController {

	private static final String TEXT_CSV = "text/csv";

	private final StockImport imports;

	ImportController(StockImport imports) {
		this.imports = imports;
	}

	@Operation(summary = "Import stock levels",
			description = "Columns `sku,onHand`. Sets stock on hand to the counted quantity (absolute, so importing "
					+ "twice changes nothing); a count below the reserved quantity is rejected. SKUs whose "
					+ "`ProductRegistered` has not reached inventory yet are reported as `pending`: import again "
					+ "until nothing is pending.")
	@io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(mediaType = TEXT_CSV,
			examples = @ExampleObject("sku,onHand\nMOUSE-001,120\nMUG-001,40\n")))
	@ApiErrorResponses.BadRequest
	@PostMapping(path = "/stock", consumes = TEXT_CSV)
	ImportReport stock(@RequestBody(required = false) String csv) {

		var rows = CsvTable.read(csv, Set.of("sku", "onhand"));

		return imports.importStock(IntStream.range(0, rows.size())
				.mapToObj(i -> new StockImportRow(i + 1, rows.get(i).get("sku"), rows.get(i).get("onhand")))
				.toList());
	}
}
