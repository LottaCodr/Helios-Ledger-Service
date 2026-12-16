package com.helios.ledger.domain.model;

import com.helios.ledger.domain.exception.InvalidAmountException;

import java.time.Instant;
import java.util.Objects;

/**
 * A single journal line. Entries are immutable and append-only: the journal is the audit trail,
 * so a correction is a new entry, never an update of an old one.
 */
public record LedgerEntry(EntryId id,
                          TransactionId transactionId,
                          AccountId accountId,
                          EntryDirection direction,
                          Money amount,
                          Instant occurredAt) {

    public LedgerEntry {
        Objects.requireNonNull(id, "id is required");
        Objects.requireNonNull(transactionId, "transactionId is required");
        Objects.requireNonNull(accountId, "accountId is required");
        Objects.requireNonNull(direction, "direction is required");
        Objects.requireNonNull(amount, "amount is required");
        Objects.requireNonNull(occurredAt, "occurredAt is required");
        if (!amount.isPositive()) {
            throw new InvalidAmountException("a journal entry must be greater than zero");
        }
    }

    public static LedgerEntry debit(TransactionId transactionId, AccountId accountId, Money amount, Instant occurredAt) {
        return new LedgerEntry(EntryId.random(), transactionId, accountId, EntryDirection.DEBIT, amount, occurredAt);
    }

    public static LedgerEntry credit(TransactionId transactionId, AccountId accountId, Money amount, Instant occurredAt) {
        return new LedgerEntry(EntryId.random(), transactionId, accountId, EntryDirection.CREDIT, amount, occurredAt);
    }

    /** Signed contribution of this line to the account balance. */
    public Money signedAmount() {
        return direction == EntryDirection.CREDIT ? amount : amount.negate();
    }
}
