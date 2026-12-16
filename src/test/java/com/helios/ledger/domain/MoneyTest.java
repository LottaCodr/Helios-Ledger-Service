package com.helios.ledger.domain;

import com.helios.ledger.domain.exception.CurrencyMismatchException;
import com.helios.ledger.domain.model.Money;
import org.junit.jupiter.api.Test;

import java.util.Currency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class MoneyTest {

    private static final Currency NGN = Currency.getInstance("NGN");
    private static final Currency JPY = Currency.getInstance("JPY");

    @Test
    void addsAndSubtractsWithoutRounding() {
        Money a = Money.ofMinor(10_050, NGN);
        Money b = Money.ofMinor(2_975, NGN);

        assertThat(a.plus(b)).isEqualTo(Money.ofMinor(13_025, NGN));
        assertThat(a.minus(b)).isEqualTo(Money.ofMinor(7_075, NGN));
    }

    @Test
    void refusesToMixCurrencies() {
        assertThatExceptionOfType(CurrencyMismatchException.class)
                .isThrownBy(() -> Money.ofMinor(100, NGN).plus(Money.ofMinor(100, JPY)));
    }

    @Test
    void formatsUsingTheCurrencysOwnFractionDigits() {
        assertThat(Money.ofMinor(123_456, NGN).toDisplayString()).isEqualTo("1234.56 NGN");
        assertThat(Money.ofMinor(-123_456, NGN).toDisplayString()).isEqualTo("-1234.56 NGN");
        assertThat(Money.ofMinor(500, JPY).toDisplayString()).isEqualTo("500 JPY");
    }

    @Test
    void comparesByAmountWithinACurrency() {
        assertThat(Money.ofMinor(500, NGN).isGreaterThan(Money.ofMinor(499, NGN))).isTrue();
        assertThat(Money.ofMinor(500, NGN).isGreaterThan(Money.ofMinor(500, NGN))).isFalse();
    }
}
