package com.example.platform.kernel;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;
import java.util.Objects;

import org.jmolecules.ddd.types.ValueObject;

/**
 * Value object for a non-negative monetary amount in a single currency.
 * <p>
 * Part of the Shared Kernel: catalog and orders agree on this concept. It never crosses a service boundary as a
 * type – integration events carry {@code amount} and {@code currency} as plain fields.
 */
public record Money(BigDecimal amount, Currency currency) implements ValueObject {

	public Money {

		Objects.requireNonNull(amount, "Amount must not be null");
		Objects.requireNonNull(currency, "Currency must not be null");

		if (amount.signum() < 0) {
			throw new IllegalArgumentException("Money must not be negative but was " + amount);
		}

		amount = amount.setScale(currency.getDefaultFractionDigits(), RoundingMode.HALF_EVEN);
	}

	public static Money of(BigDecimal amount, String currencyCode) {
		return new Money(amount, Currency.getInstance(currencyCode));
	}

	public static Money of(String amount, String currencyCode) {
		return of(new BigDecimal(amount), currencyCode);
	}

	public Money plus(Money other) {
		requireSameCurrency(other);
		return new Money(amount.add(other.amount), currency);
	}

	public Money times(int factor) {

		if (factor < 0) {
			throw new IllegalArgumentException("Factor must not be negative but was " + factor);
		}

		return new Money(amount.multiply(BigDecimal.valueOf(factor)), currency);
	}

	public String currencyCode() {
		return currency.getCurrencyCode();
	}

	private void requireSameCurrency(Money other) {

		Objects.requireNonNull(other, "Other money must not be null");

		if (!currency.equals(other.currency)) {
			throw new IllegalArgumentException(
					"Cannot combine %s with %s".formatted(currencyCode(), other.currencyCode()));
		}
	}

	@Override
	public String toString() {
		return amount.toPlainString() + " " + currencyCode();
	}
}
