package com.helios.ledger.application.port.out;

import java.time.Instant;
import java.util.UUID;

/**
 * An event read back from the outbox, ready to be handed to a broker.
 * The payload is already serialised, so the relay never has to understand it.
 */
public record IntegrationEvent(String eventId,
                               String tenantId,
                               String aggregateType,
                               UUID aggregateId,
                               String eventType,
                               String payloadJson,
                               Instant occurredAt) {
}
