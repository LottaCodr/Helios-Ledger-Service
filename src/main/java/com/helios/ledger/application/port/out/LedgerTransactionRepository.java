package com.helios.ledger.application.port.out;

import com.helios.ledger.domain.model.LedgerTransaction;
import com.helios.ledger.domain.model.TransactionId;

import java.util.Optional;

public interface LedgerTransactionRepository {

    /** Persists the transaction together with its journal entries. */
    LedgerTransaction save(LedgerTransaction transaction);

    Optional<LedgerTransaction> findByIdempotencyKey(String tenantId, String idempotencyKey);

    Optional<LedgerTransaction> findById(String tenantId, TransactionId transactionId);
}
