package com.helios.ledger.domain.model;

import com.helios.ledger.domain.exception.CurrencyMismatchException;

import java.util.Currency;
import java.util.Objects;

/**
 * A monetary amount expressed in integer minor units of a single currency.
 *
 * <p>Minor units (kobo, cents) are used instead of {@code BigDecimal} on purpose: they are exact,
 * they survive JSON/DB round-trips without scale drift, and they make the wire format and the
 * storage format identical. See {@code docs/adr/0001-money-as-minor-units.md}.
 */
public record Money(long minorUnits, Currency currency) implements Comparable<Money> {

    public Money {
        Objects.requireNonNull(currency, "currency is required");
    }

    public static Money ofMinor(long minorUnits, Currency currency) {
        return new Money(minorUnits, currency);
    }

    public static Money zero(Currency currency) {
        return new Money(0L, currency);
    }

    public Money plus(Money other) {
        Money sameCurrency = requireSameCurrency(other);
        return new Money(Math.addExact(minorUnits, sameCurrency.minorUnits), currency);
    }

    public Money minus(Money other) {
        Money sameCurrency = requireSameCurrency(other);
        return new Money(Math.subtractExact(minorUnits, sameCurrency.minorUnits), currency);
    }

    public Money negate() {
        return new Money(Math.negateExact(minorUnits), currency);
    }

    public boolean isZero() {
        return minorUnits == 0L;
    }

    public boolean isPositive() {
        return minorUnits > 0L;
    }

    public boolean isGreaterThan(Money other) {
        return compareTo(other) > 0;
    }

    /** Human readable form, only meant for logs and problem details. Never for arithmetic. */
    public String toDisplayString() {
        int fractionDigits = Math.max(currency.getDefaultFractionDigits(), 0);
        String code = currency.getCurrencyCode();
        if (fractionDigits == 0) {
            return minorUnits + " " + code;
        }
        long divisor = 1L;
        for (int i = 0; i < fractionDigits; i++) {
            divisor *= 10L;
        }
        long absolute = Math.abs(minorUnits);
        String sign = minorUnits < 0 ? "-" : "";
        return String.format("%s%d.%0" + fractionDigits + "d %s", sign, absolute / divisor, absolute % divisor, code);
    }

    @Override
    public int compareTo(Money other) {
        return Long.compare(minorUnits, requireSameCurrency(other).minorUnits);
    }

    @Override
    public String toString() {
        return toDisplayString();
    }

    private Money requireSameCurrency(Money other) {
        Objects.requireNonNull(other, "other is required");
        if (!currency.equals(other.currency)) {
            throw new CurrencyMismatchException(currency.getCurrencyCode(), other.currency.getCurrencyCode());
        }
        return other;
    }
}
