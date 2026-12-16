package com.helios.ledger.domain.model;

import com.helios.ledger.domain.exception.InvalidAmountException;
import com.helios.ledger.domain.exception.SameAccountTransferException;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * One atomic movement of money, recorded together with the journal lines it produced.
 *
 * <p>The transaction — not the individual entry — is the unit of idempotency: its
 * {@code idempotencyKey} is unique per tenant in the database, so a retried request can never
 * produce a second movement.
 */
public final class LedgerTransaction {

    private final TransactionId id;
    private final String tenantId;
    private final TransactionType type;
    private final AccountId sourceAccountId;
    private final AccountId targetAccountId;
    private final Money amount;
    private final String idempotencyKey;
    private final String requestFingerprint;
    private final String description;
    private final Instant occurredAt;
    private final List<LedgerEntry> entries;

    private LedgerTransaction(TransactionId id,
                              String tenantId,
                              TransactionType type,
                              AccountId sourceAccountId,
                              AccountId targetAccountId,
                              Money amount,
                              String idempotencyKey,
                              String requestFingerprint,
                              String description,
                              Instant occurredAt,
                              List<LedgerEntry> entries) {
        this.id = Objects.requireNonNull(id, "id is required");
        this.tenantId = Objects.requireNonNull(tenantId, "tenantId is required");
        this.type = Objects.requireNonNull(type, "type is required");
        this.sourceAccountId = sourceAccountId;
        this.targetAccountId = targetAccountId;
        this.amount = Objects.requireNonNull(amount, "amount is required");
        this.idempotencyKey = Objects.requireNonNull(idempotencyKey, "idempotencyKey is required");
        this.requestFingerprint = Objects.requireNonNull(requestFingerprint, "requestFingerprint is required");
        this.description = description;
        this.occurredAt = Objects.requireNonNull(occurredAt, "occurredAt is required");
        this.entries = List.copyOf(entries);
        if (!amount.isPositive()) {
            throw new InvalidAmountException("amount must be greater than zero");
        }
    }

    public static LedgerTransaction deposit(String tenantId,
                                            AccountId accountId,
                                            Money amount,
                                            String idempotencyKey,
                                            String requestFingerprint,
                                            String description,
                                            Instant occurredAt) {
        TransactionId id = TransactionId.random();
        return new LedgerTransaction(id, tenantId, TransactionType.DEPOSIT, null, accountId, amount,
                idempotencyKey, requestFingerprint, description, occurredAt,
                List.of(LedgerEntry.credit(id, accountId, amount, occurredAt)));
    }

    public static LedgerTransaction withdrawal(String tenantId,
                                               AccountId accountId,
                                               Money amount,
                                               String idempotencyKey,
                                               String requestFingerprint,
                                               String description,
                                               Instant occurredAt) {
        TransactionId id = TransactionId.random();
        return new LedgerTransaction(id, tenantId, TransactionType.WITHDRAWAL, accountId, null, amount,
                idempotencyKey, requestFingerprint, description, occurredAt,
                List.of(LedgerEntry.debit(id, accountId, amount, occurredAt)));
    }

    public static LedgerTransaction transfer(String tenantId,
                                             AccountId sourceAccountId,
                                             AccountId targetAccountId,
                                             Money amount,
                                             String idempotencyKey,
                                             String requestFingerprint,
                                             String description,
                                             Instant occurredAt) {
        if (sourceAccountId.equals(targetAccountId)) {
            throw new SameAccountTransferException(sourceAccountId.toString());
        }
        TransactionId id = TransactionId.random();
        return new LedgerTransaction(id, tenantId, TransactionType.TRANSFER, sourceAccountId, targetAccountId,
                amount, idempotencyKey, requestFingerprint, description, occurredAt,
                List.of(LedgerEntry.debit(id, sourceAccountId, amount, occurredAt),
                        LedgerEntry.credit(id, targetAccountId, amount, occurredAt)));
    }

    /** Rebuilds a transaction from persistence. Only adapters should call this. */
    public static LedgerTransaction rehydrate(TransactionId id,
                                              String tenantId,
                                              TransactionType type,
                                              AccountId sourceAccountId,
                                              AccountId targetAccountId,
                                              Money amount,
                                              String idempotencyKey,
                                              String requestFingerprint,
                                              String description,
                                              Instant occurredAt,
                                              List<LedgerEntry> entries) {
        return new LedgerTransaction(id, tenantId, type, sourceAccountId, targetAccountId, amount,
                idempotencyKey, requestFingerprint, description, occurredAt, entries);
    }

    /**
     * Two requests carrying the same idempotency key describe the same movement only when their
     * intent is identical; the fingerprint is what makes re-use detectable.
     */
    public boolean matchesFingerprint(String otherFingerprint) {
        return requestFingerprint.equals(otherFingerprint);
    }

    public TransactionId id() {
        return id;
    }

    public String tenantId() {
        return tenantId;
    }

    public TransactionType type() {
        return type;
    }

    public AccountId sourceAccountId() {
        return sourceAccountId;
    }

    public AccountId targetAccountId() {
        return targetAccountId;
    }

    public Money amount() {
        return amount;
    }

    public String idempotencyKey() {
        return idempotencyKey;
    }

    public String requestFingerprint() {
        return requestFingerprint;
    }

    public String description() {
        return description;
    }

    public Instant occurredAt() {
        return occurredAt;
    }

    public List<LedgerEntry> entries() {
        return entries;
    }
}
