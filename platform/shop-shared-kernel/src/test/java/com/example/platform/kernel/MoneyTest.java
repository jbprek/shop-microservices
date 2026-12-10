package com.example.platform.kernel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class MoneyTest {

	@Test
	void normalisesScaleSoEqualAmountsAreEqual() {
		assertThat(Money.of("10", "EUR")).isEqualTo(Money.of("10.00", "EUR"));
	}

	@Test
	void addsAndMultiplies() {
		assertThat(Money.of("4.50", "EUR").times(3).plus(Money.of("0.50", "EUR"))).isEqualTo(Money.of("14.00", "EUR"));
	}

	@Test
	void rejectsNegativeAmounts() {
		assertThatIllegalArgumentException().isThrownBy(() -> Money.of(new BigDecimal("-1"), "EUR"));
	}

	@Test
	void refusesToMixCurrencies() {
		assertThatIllegalArgumentException().isThrownBy(() -> Money.of("1", "EUR").plus(Money.of("1", "USD")));
	}
}
