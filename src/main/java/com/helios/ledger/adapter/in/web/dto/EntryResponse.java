package com.helios.ledger.adapter.in.web.dto;

import java.time.Instant;

public record EntryResponse(
        String id,
        String transactionId,
        String accountId,
        String direction,
        MoneyDto amount,
        Instant occurredAt) {
}
