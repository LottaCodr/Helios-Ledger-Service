package com.helios.ledger.adapter.in.web.dto;

import java.time.Instant;

public record ReconciliationResponse(
        String accountId,
        MoneyDto storedBalance,
        MoneyDto ledgerBalance,
        long entryCount,
        boolean balanced,
        Instant checkedAt) {
}
