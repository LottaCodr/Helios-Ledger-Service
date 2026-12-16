package com.helios.ledger.domain.model;

import com.helios.ledger.domain.exception.AccountNotActiveException;
import com.helios.ledger.domain.exception.AccountStateException;
import com.helios.ledger.domain.exception.CurrencyMismatchException;
import com.helios.ledger.domain.exception.InsufficientFundsException;
import com.helios.ledger.domain.exception.InvalidAmountException;

import java.time.Instant;
import java.util.Currency;
import java.util.Objects;

/**
 * Aggregate root for a single-currency account.
 *
 * <p>The account is the only place that knows how a balance may change. Every invariant that would
 * cost money if it were violated lives here — not in a service, not in a controller, not in a SQL
 * constraint alone:
 * <ul>
 *   <li>a balance can never go negative (no overdraft in this product),</li>
 *   <li>no movement may change the currency of an account,</li>
 *   <li>a frozen account may receive money but never pay it out,</li>
 *   <li>an account may only be closed once its balance is zero, and never reopened.</li>
 * </ul>
 *
 * <p>Because the class has no framework dependency it can be exercised with plain JUnit, and the
 * rules stay true no matter which adapter (HTTP today, message consumer tomorrow) is driving it.
 */
public final class Account {

    private final AccountId id;
    private final String tenantId;
    private final String ownerReference;
    private final Currency currency;
    private final Instant createdAt;

    private Money balance;
    private AccountStatus status;
    private Instant updatedAt;
    private long version;

    private Account(AccountId id,
                    String tenantId,
                    String ownerReference,
                    Currency currency,
                    Money balance,
                    AccountStatus status,
                    Instant createdAt,
                    Instant updatedAt,
                    long version) {
        this.id = Objects.requireNonNull(id, "id is required");
        this.tenantId = requireText(tenantId, "tenantId");
        this.ownerReference = requireText(ownerReference, "ownerReference");
        this.currency = Objects.requireNonNull(currency, "currency is required");
        this.balance = Objects.requireNonNull(balance, "balance is required");
        this.status = Objects.requireNonNull(status, "status is required");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt is required");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt is required");
        this.version = version;
    }

    /** Factory for a brand new account: always active and always empty. */
    public static Account open(AccountId id, String tenantId, String ownerReference, Currency currency, Instant now) {
        return new Account(id, tenantId, ownerReference, currency, Money.zero(currency),
                AccountStatus.ACTIVE, now, now, 0L);
    }

    /** Rebuilds an account from persistence. Only adapters should call this. */
    public static Account rehydrate(AccountId id,
                                    String tenantId,
                                    String ownerReference,
                                    Currency currency,
                                    Money balance,
                                    AccountStatus status,
                                    Instant createdAt,
                                    Instant updatedAt,
                                    long version) {
        return new Account(id, tenantId, ownerReference, currency, balance, status, createdAt, updatedAt, version);
    }

    public void credit(Money amount, Instant now) {
        requireSameCurrencyAndPositive(amount);
        if (status.blocksCredits()) {
            throw new AccountNotActiveException(id.toString(), status.name());
        }
        this.balance = this.balance.plus(amount);
        this.updatedAt = Objects.requireNonNull(now, "now is required");
    }

    public void debit(Money amount, Instant now) {
        requireSameCurrencyAndPositive(amount);
        if (status.blocksDebits()) {
            throw new AccountNotActiveException(id.toString(), status.name());
        }
        if (amount.isGreaterThan(balance)) {
            throw new InsufficientFundsException(id.toString(), balance.toDisplayString(), amount.toDisplayString());
        }
        this.balance = this.balance.minus(amount);
        this.updatedAt = Objects.requireNonNull(now, "now is required");
    }

    public void changeStatus(AccountStatus target, Instant now) {
        Objects.requireNonNull(target, "target status is required");
        if (status.isTerminal()) {
            throw AccountStateException.terminal(id.toString(), status.name());
        }
        if (target == status) {
            return;
        }
        if (target.isTerminal() && !balance.isZero()) {
            throw AccountStateException.balanceNotZero(id.toString(), balance.toDisplayString());
        }
        this.status = target;
        this.updatedAt = Objects.requireNonNull(now, "now is required");
    }

    public boolean canDebit() {
        return !status.blocksDebits();
    }

    public AccountId id() {
        return id;
    }

    public String tenantId() {
        return tenantId;
    }

    public String ownerReference() {
        return ownerReference;
    }

    public Currency currency() {
        return currency;
    }

    public Money balance() {
        return balance;
    }

    public AccountStatus status() {
        return status;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant updatedAt() {
        return updatedAt;
    }

    public long version() {
        return version;
    }

    @Override
    public String toString() {
        return "Account[%s, %s, %s %s]".formatted(id, status, balance.toDisplayString(), ownerReference);
    }

    private void requireSameCurrencyAndPositive(Money amount) {
        Objects.requireNonNull(amount, "amount is required");
        if (!amount.currency().equals(currency)) {
            throw new CurrencyMismatchException(currency.getCurrencyCode(), amount.currency().getCurrencyCode());
        }
        if (!amount.isPositive()) {
            throw new InvalidAmountException("amount must be greater than zero");
        }
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value;
    }
}
