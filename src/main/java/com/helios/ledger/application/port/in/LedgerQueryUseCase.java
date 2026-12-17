package com.helios.ledger.application.port.in;

import com.helios.ledger.application.model.PageResult;
import com.helios.ledger.domain.model.AccountId;
import com.helios.ledger.domain.model.LedgerEntry;
import com.helios.ledger.domain.model.LedgerTransaction;
import com.helios.ledger.domain.model.TransactionId;

import java.time.Instant;

public interface LedgerQueryUseCase {

    PageResult<LedgerEntry> entries(AccountId accountId, Instant from, Instant to, int page, int size);

    LedgerTransaction transaction(TransactionId transactionId);
}
