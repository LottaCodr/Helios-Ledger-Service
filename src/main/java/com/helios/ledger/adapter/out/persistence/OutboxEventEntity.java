package com.helios.ledger.adapter.out.persistence;

import com.helios.ledger.application.port.out.IntegrationEvent;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "outbox_event")
class OutboxEventEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, length = 64, updatable = false)
    private String tenantId;

    @Column(name = "aggregate_type", nullable = false, length = 32, updatable = false)
    private String aggregateType;

    @Column(name = "aggregate_id", nullable = false, updatable = false)
    private UUID aggregateId;

    @Column(name = "event_type", nullable = false, length = 64, updatable = false)
    private String eventType;

    @Column(name = "payload", nullable = false, updatable = false)
    private String payload;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "attempts", nullable = false)
    private int attempts;

    protected OutboxEventEntity() {
        // for JPA
    }

    static OutboxEventEntity newFrom(UUID id, String tenantId, String aggregateType, UUID aggregateId,
                                     String eventType, String payload, Instant occurredAt) {
        OutboxEventEntity entity = new OutboxEventEntity();
        entity.id = id;
        entity.tenantId = tenantId;
        entity.aggregateType = aggregateType;
        entity.aggregateId = aggregateId;
        entity.eventType = eventType;
        entity.payload = payload;
        entity.occurredAt = occurredAt;
        entity.attempts = 0;
        return entity;
    }

    void markPublished(Instant now) {
        this.publishedAt = now;
        this.attempts = this.attempts + 1;
    }

    IntegrationEvent toIntegrationEvent() {
        return new IntegrationEvent(id.toString(), tenantId, aggregateType, aggregateId, eventType, payload, occurredAt);
    }

    UUID getId() {
        return id;
    }

    Instant getPublishedAt() {
        return publishedAt;
    }

    int getAttempts() {
        return attempts;
    }
}
