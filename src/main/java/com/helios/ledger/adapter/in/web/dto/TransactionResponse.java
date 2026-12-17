package com.helios.ledger.adapter.in.web.dto;

import java.time.Instant;
import java.util.List;

public record TransactionResponse(
        String id,
        String type,
        String sourceAccountId,
        String targetAccountId,
        MoneyDto amount,
        String description,
        String idempotencyKey,
        Instant occurredAt,
        List<EntryResponse> entries) {
}
