package com.example.platform.kernel;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * One page of a result plus the total number of elements across all pages.
 *
 * @param content the elements of this page, at most {@code size}
 * @param page zero-based page number
 * @param size requested page size
 * @param totalElements number of elements across all pages
 */
public record Page<T>(List<T> content, int page, int size, long totalElements) {

	public Page {

		Objects.requireNonNull(content, "Content must not be null");
		content = List.copyOf(content);

		if (page < 0 || size < 1 || totalElements < 0) {
			throw new IllegalArgumentException("Invalid page %d of size %d with %d elements".formatted(page, size,
					totalElements));
		}
	}

	public static <T> Page<T> of(List<T> content, PageRequest request, long totalElements) {
		return new Page<>(content, request.page(), request.size(), totalElements);
	}

	public static <T> Page<T> empty(PageRequest request) {
		return of(List.of(), request, 0);
	}

	public int totalPages() {
		return (int) ((totalElements + size - 1) / size);
	}

	public boolean hasNext() {
		return page + 1 < totalPages();
	}

	public <R> Page<R> map(Function<? super T, ? extends R> mapper) {
		return new Page<>(content.stream().<R>map(mapper).toList(), page, size, totalElements);
	}
}
