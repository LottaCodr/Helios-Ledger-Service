package com.helios.ledger.adapter.in.web.dto;

import java.time.Instant;

public record MovementResponse(
        String transactionId,
        String type,
        String sourceAccountId,
        String targetAccountId,
        MoneyDto amount,
        String description,
        Instant occurredAt,
        boolean replayed,
        MoneyDto sourceBalanceAfter,
        MoneyDto targetBalanceAfter) {
}
