package com.helios.ledger.domain;

import com.helios.ledger.domain.exception.AccountNotActiveException;
import com.helios.ledger.domain.exception.AccountStateException;
import com.helios.ledger.domain.exception.CurrencyMismatchException;
import com.helios.ledger.domain.exception.InsufficientFundsException;
import com.helios.ledger.domain.exception.InvalidAmountException;
import com.helios.ledger.domain.model.Account;
import com.helios.ledger.domain.model.AccountId;
import com.helios.ledger.domain.model.AccountStatus;
import com.helios.ledger.domain.model.Money;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Currency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * Pure domain tests: no Spring, no database, no mocks. They run in milliseconds and they are the
 * tests that actually protect the money.
 */
class AccountTest {

    private static final Currency NGN = Currency.getInstance("NGN");
    private static final Currency USD = Currency.getInstance("USD");
    private static final Instant NOW = Instant.parse("2026-01-15T10:00:00Z");

    private static Account newAccount() {
        return Account.open(AccountId.random(), "tenant-a", "customer-42", NGN, NOW);
    }

    @Nested
    @DisplayName("opening")
    class Opening {

        @Test
        void startsActiveAndEmpty() {
            Account account = newAccount();

            assertThat(account.status()).isEqualTo(AccountStatus.ACTIVE);
            assertThat(account.balance()).isEqualTo(Money.zero(NGN));
            assertThat(account.version()).isZero();
        }

        @Test
        void rejectsBlankOwnerReference() {
            assertThatExceptionOfType(IllegalArgumentException.class)
                    .isThrownBy(() -> Account.open(AccountId.random(), "tenant-a", " ", NGN, NOW));
        }
    }

    @Nested
    @DisplayName("crediting")
    class Crediting {

        @Test
        void increasesTheBalance() {
            Account account = newAccount();

            account.credit(Money.ofMinor(25_000, NGN), NOW);

            assertThat(account.balance()).isEqualTo(Money.ofMinor(25_000, NGN));
        }

        @Test
        void rejectsZeroAndNegativeAmounts() {
            Account account = newAccount();

            assertThatExceptionOfType(InvalidAmountException.class)
                    .isThrownBy(() -> account.credit(Money.ofMinor(0, NGN), NOW));
            assertThatExceptionOfType(InvalidAmountException.class)
                    .isThrownBy(() -> account.credit(Money.ofMinor(-500, NGN), NOW));
        }

        @Test
        void rejectsAForeignCurrency() {
            Account account = newAccount();

            assertThatExceptionOfType(CurrencyMismatchException.class)
                    .isThrownBy(() -> account.credit(Money.ofMinor(100, USD), NOW))
                    .withMessageContaining("NGN");
        }

        @Test
        void isAllowedWhileFrozen() {
            Account account = newAccount();
            account.changeStatus(AccountStatus.FROZEN, NOW);

            account.credit(Money.ofMinor(1_000, NGN), NOW);

            assertThat(account.balance()).isEqualTo(Money.ofMinor(1_000, NGN));
        }

        @Test
        void isRejectedOnceClosed() {
            Account account = newAccount();
            account.changeStatus(AccountStatus.CLOSED, NOW);

            assertThatExceptionOfType(AccountNotActiveException.class)
                    .isThrownBy(() -> account.credit(Money.ofMinor(1_000, NGN), NOW));
        }
    }

    @Nested
    @DisplayName("debiting")
    class Debiting {

        @Test
        void decreasesTheBalance() {
            Account account = newAccount();
            account.credit(Money.ofMinor(10_000, NGN), NOW);

            account.debit(Money.ofMinor(4_000, NGN), NOW);

            assertThat(account.balance()).isEqualTo(Money.ofMinor(6_000, NGN));
        }

        @Test
        void allowsDebitingTheExactBalance() {
            Account account = newAccount();
            account.credit(Money.ofMinor(4_000, NGN), NOW);

            account.debit(Money.ofMinor(4_000, NGN), NOW);

            assertThat(account.balance()).isEqualTo(Money.zero(NGN));
        }

        @Test
        void refusesToOverdraw() {
            Account account = newAccount();
            account.credit(Money.ofMinor(4_000, NGN), NOW);

            assertThatExceptionOfType(InsufficientFundsException.class)
                    .isThrownBy(() -> account.debit(Money.ofMinor(4_001, NGN), NOW));
            assertThat(account.balance()).isEqualTo(Money.ofMinor(4_000, NGN));
        }

        @Test
        void isRejectedWhileFrozen() {
            Account account = newAccount();
            account.credit(Money.ofMinor(4_000, NGN), NOW);
            account.changeStatus(AccountStatus.FROZEN, NOW);

            assertThatExceptionOfType(AccountNotActiveException.class)
                    .isThrownBy(() -> account.debit(Money.ofMinor(1_000, NGN), NOW));
        }
    }

    @Nested
    @DisplayName("lifecycle")
    class Lifecycle {

        @Test
        void canBeFrozenAndReactivated() {
            Account account = newAccount();

            account.changeStatus(AccountStatus.FROZEN, NOW);
            assertThat(account.status()).isEqualTo(AccountStatus.FROZEN);

            account.changeStatus(AccountStatus.ACTIVE, NOW);
            assertThat(account.status()).isEqualTo(AccountStatus.ACTIVE);
        }

        @Test
        void canOnlyBeClosedWhenEmpty() {
            Account account = newAccount();
            account.credit(Money.ofMinor(1_000, NGN), NOW);

            assertThatExceptionOfType(AccountStateException.class)
                    .isThrownBy(() -> account.changeStatus(AccountStatus.CLOSED, NOW))
                    .withMessageContaining("holds");
        }

        @Test
        void closingIsTerminal() {
            Account account = newAccount();
            account.changeStatus(AccountStatus.CLOSED, NOW);

            assertThatExceptionOfType(AccountStateException.class)
                    .isThrownBy(() -> account.changeStatus(AccountStatus.ACTIVE, NOW));
        }
    }

    @Test
    @DisplayName("a rehydrated account keeps the state it was persisted with")
    void rehydrationRoundTrip() {
        Account original = newAccount();
        original.credit(Money.ofMinor(7_500, NGN), NOW);

        Account restored = Account.rehydrate(original.id(), original.tenantId(), original.ownerReference(),
                original.currency(), original.balance(), original.status(), original.createdAt(),
                original.updatedAt(), 3L);

        assertThat(restored.balance()).isEqualTo(original.balance());
        assertThat(restored.version()).isEqualTo(3L);
        assertThat(restored.status()).isEqualTo(AccountStatus.ACTIVE);
    }
}
