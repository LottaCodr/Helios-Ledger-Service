package com.helios.ledger.adapter.in.web.dto;

import java.time.Instant;

public record AccountResponse(
        String id,
        String ownerReference,
        String currency,
        long balanceMinor,
        String status,
        Instant createdAt,
        Instant updatedAt,
        long version) {
}
