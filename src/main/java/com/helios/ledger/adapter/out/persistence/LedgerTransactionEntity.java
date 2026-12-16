package com.helios.ledger.adapter.out.persistence;

import com.helios.ledger.domain.model.LedgerTransaction;
import com.helios.ledger.domain.model.TransactionType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ledger_transaction")
class LedgerTransactionEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, length = 64, updatable = false)
    private String tenantId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 16, updatable = false)
    private TransactionType type;

    @Column(name = "source_account_id")
    private UUID sourceAccountId;

    @Column(name = "target_account_id")
    private UUID targetAccountId;

    @Column(name = "amount_minor", nullable = false)
    private long amountMinor;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Column(name = "idempotency_key", nullable = false, length = 128, updatable = false)
    private String idempotencyKey;

    @Column(name = "request_fingerprint", nullable = false, length = 64, updatable = false)
    private String requestFingerprint;

    @Column(name = "description", length = 255)
    private String description;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    protected LedgerTransactionEntity() {
        // for JPA
    }

    static LedgerTransactionEntity from(LedgerTransaction transaction) {
        LedgerTransactionEntity entity = new LedgerTransactionEntity();
        entity.id = transaction.id().value();
        entity.tenantId = transaction.tenantId();
        entity.type = transaction.type();
        entity.sourceAccountId = transaction.sourceAccountId() == null ? null : transaction.sourceAccountId().value();
        entity.targetAccountId = transaction.targetAccountId() == null ? null : transaction.targetAccountId().value();
        entity.amountMinor = transaction.amount().minorUnits();
        entity.currency = transaction.amount().currency().getCurrencyCode();
        entity.idempotencyKey = transaction.idempotencyKey();
        entity.requestFingerprint = transaction.requestFingerprint();
        entity.description = transaction.description();
        entity.occurredAt = transaction.occurredAt();
        return entity;
    }

    UUID getId() {
        return id;
    }

    String getTenantId() {
        return tenantId;
    }

    TransactionType getType() {
        return type;
    }

    UUID getSourceAccountId() {
        return sourceAccountId;
    }

    UUID getTargetAccountId() {
        return targetAccountId;
    }

    long getAmountMinor() {
        return amountMinor;
    }

    String getCurrency() {
        return currency;
    }

    String getIdempotencyKey() {
        return idempotencyKey;
    }

    String getRequestFingerprint() {
        return requestFingerprint;
    }

    String getDescription() {
        return description;
    }

    Instant getOccurredAt() {
        return occurredAt;
    }
}
