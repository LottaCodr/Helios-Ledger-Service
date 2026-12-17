package com.helios.ledger.support;

import com.helios.ledger.application.port.out.LedgerTransactionRepository;
import com.helios.ledger.domain.model.LedgerTransaction;
import com.helios.ledger.domain.model.TransactionId;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public class InMemoryLedgerTransactionRepository implements LedgerTransactionRepository {

    private final Map<TransactionId, LedgerTransaction> store = new LinkedHashMap<>();

    @Override
    public LedgerTransaction save(LedgerTransaction transaction) {
        store.put(transaction.id(), transaction);
        return transaction;
    }

    @Override
    public Optional<LedgerTransaction> findByIdempotencyKey(String tenantId, String idempotencyKey) {
        return store.values().stream()
                .filter(transaction -> transaction.tenantId().equals(tenantId))
                .filter(transaction -> transaction.idempotencyKey().equals(idempotencyKey))
                .findFirst();
    }

    @Override
    public Optional<LedgerTransaction> findById(String tenantId, TransactionId transactionId) {
        return Optional.ofNullable(store.get(transactionId))
                .filter(transaction -> transaction.tenantId().equals(tenantId));
    }

    public int count() {
        return store.size();
    }

    public void clear() {
        store.clear();
    }
}
