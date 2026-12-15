package com.example.shop.inventory.port.in;

import java.util.List;

import com.example.shop.inventory.port.in.dto.ImportReport;
import com.example.shop.inventory.port.in.dto.StockImportRow;

/**
 * Bulk import of stock levels for the initial load and later stock takes (docs/adr/0019).
 * <p>
 * Sets stock on hand to the counted quantity per SKU, so importing the same rows again changes nothing. Each row is
 * applied in its own transaction; a failing row is reported and does not stop the others. SKUs inventory does not
 * track yet are reported as pending rather than failed: run the import after the catalog import, and repeat it until
 * nothing is pending.
 */
public interface StockImport {

	ImportReport importStock(List<StockImportRow> rows);
}
