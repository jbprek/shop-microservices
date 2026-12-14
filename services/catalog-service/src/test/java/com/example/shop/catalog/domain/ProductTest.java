package com.example.shop.catalog.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import com.example.platform.events.catalog.ProductDiscontinued;
import com.example.platform.events.catalog.ProductPriceChanged;
import com.example.platform.events.catalog.ProductRegistered;
import com.example.platform.kernel.DomainException;
import com.example.platform.kernel.Money;

class ProductTest {

	static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

	Product product = Product.register(new Sku("mug-001"), "Coffee mug", Money.of("4.50", "EUR"), NOW);

	@Test
	void registeringRecordsEventWithFullState() {

		assertThat(product.getSku().value()).isEqualTo("MUG-001");
		assertThat(product.pullDomainEvents()).singleElement()
				.isInstanceOfSatisfying(ProductRegistered.class, event -> {
					assertThat(event.productId()).isEqualTo(product.getId().value());
					assertThat(event.price()).isEqualByComparingTo("4.50");
					assertThat(event.currency()).isEqualTo("EUR");
				});
	}

	@Test
	void repricingRecordsEventOnlyIfPriceChanged() {

		product.pullDomainEvents();

		product.changePrice(Money.of("4.50", "EUR"), NOW);
		assertThat(product.pullDomainEvents()).isEmpty();

		product.changePrice(Money.of("5.00", "EUR"), NOW);
		assertThat(product.pullDomainEvents()).singleElement().isInstanceOf(ProductPriceChanged.class);
	}

	@Test
	void discontinuingIsIdempotentAndFinal() {

		product.pullDomainEvents();

		product.discontinue(NOW);
		product.discontinue(NOW);

		assertThat(product.pullDomainEvents()).singleElement().isInstanceOf(ProductDiscontinued.class);
		assertThatExceptionOfType(DomainException.class)
				.isThrownBy(() -> product.changePrice(Money.of("5", "EUR"), NOW));
	}

	@Test
	void registersOptionalDetails() {

		var category = CategoryId.newId();
		var subcategory = CategoryId.newId();

		var detailed = Product.register(new Sku("MUG-002"), "Mug", Money.of("4.50", "EUR"), category, subcategory,
				new ImageUrl("https://cdn.example.com/mug.jpg"), "  Stoneware mug  ", NOW);

		assertThat(detailed.getCategoryId()).isEqualTo(category);
		assertThat(detailed.getSubcategoryId()).isEqualTo(subcategory);
		assertThat(detailed.getImageUrl().value()).isEqualTo("https://cdn.example.com/mug.jpg");
		assertThat(detailed.getDescription()).isEqualTo("Stoneware mug");
	}

	@Test
	void blankDescriptionBecomesNullAndTooLongIsRejected() {

		var blank = Product.register(new Sku("MUG-003"), "Mug", Money.of("1", "EUR"), null, null, null, "  ", NOW);
		assertThat(blank.getDescription()).isNull();

		assertThatIllegalArgumentException().isThrownBy(() -> Product.register(new Sku("MUG-004"), "Mug",
				Money.of("1", "EUR"), null, null, null, "x".repeat(4001), NOW));
	}

	@Test
	void subcategoryRequiresCategory() {
		assertThatExceptionOfType(DomainException.class).isThrownBy(() -> Product.register(new Sku("MUG-005"),
				"Mug", Money.of("1", "EUR"), null, CategoryId.newId(), null, null, NOW));
	}

	@Test
	void rejectsInvalidImageUrls() {
		assertThatIllegalArgumentException().isThrownBy(() -> new ImageUrl("ftp://example.com/a.jpg"));
		assertThatIllegalArgumentException().isThrownBy(() -> new ImageUrl("/relative/a.jpg"));
		assertThatIllegalArgumentException().isThrownBy(() -> new ImageUrl("https://exa mple.com/a.jpg"));
	}

	@Test
	void rejectsInvalidSku() {
		assertThatIllegalArgumentException().isThrownBy(() -> new Sku("no spaces allowed"));
	}
}
