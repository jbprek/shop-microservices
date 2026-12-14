package com.example.platform.kernel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;

import org.junit.jupiter.api.Test;

class PageTest {

	@Test
	void computesTotalPagesAndNext() {

		var page = Page.of(List.of("a", "b"), PageRequest.of(0, 2), 5);

		assertThat(page.totalPages()).isEqualTo(3);
		assertThat(page.hasNext()).isTrue();
		assertThat(Page.of(List.of("e"), PageRequest.of(2, 2), 5).hasNext()).isFalse();
		assertThat(Page.empty(PageRequest.first()).totalPages()).isZero();
	}

	@Test
	void mapsContentAndKeepsPaging() {

		var page = Page.of(List.of(1, 2), PageRequest.of(1, 2), 4).map(String::valueOf);

		assertThat(page.content()).containsExactly("1", "2");
		assertThat(page.page()).isEqualTo(1);
		assertThat(page.totalElements()).isEqualTo(4);
	}

	@Test
	void validatesRequest() {

		assertThat(PageRequest.of(3, 10).offset()).isEqualTo(30);
		assertThatIllegalArgumentException().isThrownBy(() -> PageRequest.of(-1, 10));
		assertThatIllegalArgumentException().isThrownBy(() -> PageRequest.of(0, 0));
		assertThatIllegalArgumentException().isThrownBy(() -> PageRequest.of(0, PageRequest.MAX_SIZE + 1));
	}
}
