package com.helios.ledger.application.port.out;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** An integration event that downstream systems (notifications, analytics, risk) react to. */
public record DomainEvent(String tenantId,
                          String aggregateType,
                          UUID aggregateId,
                          String eventType,
                          Map<String, Object> payload,
                          Instant occurredAt) {

    public DomainEvent {
        payload = payload == null ? Map.of() : Map.copyOf(payload);
    }
}
