package com.helios.ledger.adapter.out.persistence;

import com.helios.ledger.application.port.out.DomainEvent;
import com.helios.ledger.application.port.out.OutboxPort;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

@Component
class OutboxPersistenceAdapter implements OutboxPort {

    private final OutboxEventJpaRepository repository;
    private final ObjectMapper objectMapper;

    OutboxPersistenceAdapter(OutboxEventJpaRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Override
    public void append(DomainEvent event) {
        String payload = objectMapper.writeValueAsString(event.payload());
        repository.save(OutboxEventEntity.newFrom(UUID.randomUUID(), event.tenantId(), event.aggregateType(),
                event.aggregateId(), event.eventType(), payload, event.occurredAt()));
    }
}
