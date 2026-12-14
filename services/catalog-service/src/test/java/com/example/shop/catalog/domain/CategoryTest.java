package com.example.shop.catalog.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

import com.example.platform.kernel.DomainException;

class CategoryTest {

	@Test
	void buildsTwoLevelHierarchy() {

		var kitchen = Category.topLevel("  Kitchen ");
		var mugs = Category.subcategoryOf(kitchen, "Mugs");

		assertThat(kitchen.getName()).isEqualTo("Kitchen");
		assertThat(kitchen.isTopLevel()).isTrue();
		assertThat(mugs.isTopLevel()).isFalse();
		assertThat(mugs.isSubcategoryOf(kitchen.getId())).isTrue();
	}

	@Test
	void rejectsThirdLevel() {

		var mugs = Category.subcategoryOf(Category.topLevel("Kitchen"), "Mugs");

		assertThatExceptionOfType(DomainException.class).isThrownBy(() -> Category.subcategoryOf(mugs, "Espresso"));
	}

	@Test
	void rejectsInvalidNames() {
		assertThatIllegalArgumentException().isThrownBy(() -> Category.topLevel(" "));
		assertThatIllegalArgumentException().isThrownBy(() -> Category.topLevel("x".repeat(101)));
	}
}
