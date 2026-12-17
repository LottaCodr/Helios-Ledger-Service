package com.helios.ledger.adapter.out.persistence;

import com.helios.ledger.application.port.out.LedgerTransactionRepository;
import com.helios.ledger.domain.model.AccountId;
import com.helios.ledger.domain.model.LedgerEntry;
import com.helios.ledger.domain.model.LedgerTransaction;
import com.helios.ledger.domain.model.Money;
import com.helios.ledger.domain.model.TransactionId;
import com.helios.ledger.domain.model.TransactionType;
import org.springframework.stereotype.Component;

import java.util.Currency;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
class LedgerTransactionPersistenceAdapter implements LedgerTransactionRepository {

    private final LedgerTransactionJpaRepository transactions;
    private final LedgerEntryJpaRepository entries;

    LedgerTransactionPersistenceAdapter(LedgerTransactionJpaRepository transactions,
                                        LedgerEntryJpaRepository entries) {
        this.transactions = transactions;
        this.entries = entries;
    }

    @Override
    public LedgerTransaction save(LedgerTransaction transaction) {
        LedgerTransactionEntity saved = transactions.save(LedgerTransactionEntity.from(transaction));
        List<LedgerEntryEntity> lines = transaction.entries().stream()
                .map(entry -> LedgerEntryEntity.from(transaction.tenantId(), entry))
                .toList();
        entries.saveAll(lines);
        return toDomain(saved, lines);
    }

    @Override
    public Optional<LedgerTransaction> findByIdempotencyKey(String tenantId, String idempotencyKey) {
        return transactions.findByTenantIdAndIdempotencyKey(tenantId, idempotencyKey)
                .map(entity -> toDomain(entity, entryEntities(tenantId, entity)));
    }

    @Override
    public Optional<LedgerTransaction> findById(String tenantId, TransactionId transactionId) {
        return transactions.findByIdAndTenantId(transactionId.value(), tenantId)
                .map(entity -> toDomain(entity, entryEntities(tenantId, entity)));
    }

    private List<LedgerEntryEntity> entryEntities(String tenantId, LedgerTransactionEntity entity) {
        return entries.findByTenantIdAndTransactionId(tenantId, entity.getId());
    }

    private static LedgerTransaction toDomain(LedgerTransactionEntity entity, List<LedgerEntryEntity> lines) {
        Currency currency = Currency.getInstance(entity.getCurrency());
        List<LedgerEntry> entries = lines.stream().map(LedgerEntryEntity::toDomain).toList();
        return LedgerTransaction.rehydrate(
                TransactionId.of(UUID.fromString(entity.getId().toString())),
                entity.getTenantId(),
                entity.getType(),
                entity.getSourceAccountId() == null ? null : AccountId.of(entity.getSourceAccountId()),
                entity.getTargetAccountId() == null ? null : AccountId.of(entity.getTargetAccountId()),
                Money.ofMinor(entity.getAmountMinor(), currency),
                entity.getIdempotencyKey(),
                entity.getRequestFingerprint(),
                entity.getDescription(),
                entity.getOccurredAt(),
                entries);
    }
}
