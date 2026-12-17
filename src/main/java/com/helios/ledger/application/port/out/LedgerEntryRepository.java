package com.helios.ledger.application.port.out;

import com.helios.ledger.application.model.EntryTotals;
import com.helios.ledger.application.model.PageResult;
import com.helios.ledger.domain.model.AccountId;
import com.helios.ledger.domain.model.LedgerEntry;

import java.time.Instant;

public interface LedgerEntryRepository {

    PageResult<LedgerEntry> findByAccount(String tenantId, AccountId accountId, Instant from, Instant to, int page, int size);

    EntryTotals totalsFor(String tenantId, AccountId accountId);
}
