package com.example.shop.inventory.port.in.dto;

import java.util.List;

/**
 * Outcome of an import. Every row is counted exactly once: {@code rows = applied + unchanged + pending + failed}.
 *
 * @param applied rows that changed stock on hand
 * @param unchanged rows that matched the current stock; re-importing a file yields only these
 * @param pending rows for SKUs inventory does not track yet; import them again once the catalog's events arrived
 * @param failed rows rejected with an {@link ImportIssue.Severity#ERROR}
 */
public record ImportReport(int rows, int applied, int unchanged, int pending, int failed, List<ImportIssue> issues) {}
