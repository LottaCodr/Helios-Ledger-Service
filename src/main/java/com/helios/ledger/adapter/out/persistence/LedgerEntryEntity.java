package com.helios.ledger.adapter.out.persistence;

import com.helios.ledger.domain.model.AccountId;
import com.helios.ledger.domain.model.EntryDirection;
import com.helios.ledger.domain.model.EntryId;
import com.helios.ledger.domain.model.LedgerEntry;
import com.helios.ledger.domain.model.Money;
import com.helios.ledger.domain.model.TransactionId;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Currency;
import java.util.UUID;

@Entity
@Table(name = "ledger_entry")
class LedgerEntryEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, length = 64, updatable = false)
    private String tenantId;

    @Column(name = "transaction_id", nullable = false, updatable = false)
    private UUID transactionId;

    @Column(name = "account_id", nullable = false, updatable = false)
    private UUID accountId;

    @Enumerated(EnumType.STRING)
    @Column(name = "direction", nullable = false, length = 8, updatable = false)
    private EntryDirection direction;

    @Column(name = "amount_minor", nullable = false, updatable = false)
    private long amountMinor;

    @Column(name = "currency", nullable = false, length = 3, updatable = false)
    private String currency;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    protected LedgerEntryEntity() {
        // for JPA
    }

    static LedgerEntryEntity from(String tenantId, LedgerEntry entry) {
        LedgerEntryEntity entity = new LedgerEntryEntity();
        entity.id = entry.id().value();
        entity.tenantId = tenantId;
        entity.transactionId = entry.transactionId().value();
        entity.accountId = entry.accountId().value();
        entity.direction = entry.direction();
        entity.amountMinor = entry.amount().minorUnits();
        entity.currency = entry.amount().currency().getCurrencyCode();
        entity.occurredAt = entry.occurredAt();
        return entity;
    }

    LedgerEntry toDomain() {
        return new LedgerEntry(EntryId.of(id), TransactionId.of(transactionId), AccountId.of(accountId),
                direction, Money.ofMinor(amountMinor, Currency.getInstance(currency)), occurredAt);
    }

    UUID getId() {
        return id;
    }

    UUID getTransactionId() {
        return transactionId;
    }

    UUID getAccountId() {
        return accountId;
    }

    EntryDirection getDirection() {
        return direction;
    }

    long getAmountMinor() {
        return amountMinor;
    }

    String getCurrency() {
        return currency;
    }

    Instant getOccurredAt() {
        return occurredAt;
    }
}
