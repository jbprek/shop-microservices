package com.example.shop.catalog.application;

import java.util.ArrayList;
import java.util.List;

import com.example.shop.catalog.port.in.dto.ImportIssue;
import com.example.shop.catalog.port.in.dto.ImportIssue.Severity;
import com.example.shop.catalog.port.in.dto.ImportReport;

/**
 * Collects the outcome of each row of an import.
 */
final class ImportReportBuilder {

	private int rows;
	private int applied;
	private int unchanged;
	private int failed;
	private final List<ImportIssue> issues = new ArrayList<>();

	void applied() {
		rows++;
		applied++;
	}

	void unchanged() {
		rows++;
		unchanged++;
	}

	void failed(int row, String key, String message) {
		rows++;
		failed++;
		issues.add(new ImportIssue(row, key, Severity.ERROR, message));
	}

	/** Does not count the row: it is still counted as applied or unchanged. */
	void warning(int row, String key, String message) {
		issues.add(new ImportIssue(row, key, Severity.WARNING, message));
	}

	ImportReport build() {
		return new ImportReport(rows, applied, unchanged, failed, List.copyOf(issues));
	}
}
