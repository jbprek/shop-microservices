package com.example.shop.catalog.adapter.in.web;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

import com.example.platform.kernel.Page;

/**
 * JSON shape of one page of a listing. Spelled out here (instead of serialising {@link Page}) so that the REST
 * contract does not change when the kernel type does.
 */
@Schema(name = "Page")
record PageResponse<T>(
		@Schema(description = "Elements of this page") List<T> content,
		@Schema(description = "Zero-based page number", example = "0") int page,
		@Schema(description = "Requested page size", example = "20") int size,
		@Schema(description = "Elements across all pages", example = "42") long totalElements,
		@Schema(description = "Number of pages", example = "3") int totalPages,
		@Schema(description = "Whether a further page exists") boolean hasNext) {

	static <T> PageResponse<T> of(Page<T> page) {
		return new PageResponse<>(page.content(), page.page(), page.size(), page.totalElements(), page.totalPages(),
				page.hasNext());
	}
}
