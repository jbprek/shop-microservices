package com.example.shop.catalog.port.in.dto;

import java.util.List;

/**
 * Outcome of an import. Every row is counted exactly once: {@code rows = applied + unchanged + failed}.
 *
 * @param applied rows that changed something (created, repriced, discontinued)
 * @param unchanged rows that matched the current state; re-importing a file yields only these
 * @param failed rows rejected with an {@link ImportIssue.Severity#ERROR}
 */
public record ImportReport(int rows, int applied, int unchanged, int failed, List<ImportIssue> issues) {}
