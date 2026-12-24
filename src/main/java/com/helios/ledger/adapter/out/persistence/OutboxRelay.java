package com.helios.ledger.adapter.out.persistence;

import com.helios.ledger.application.port.out.IntegrationEventPublisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;

/**
 * Publishes committed outbox records, then marks them published — at-least-once delivery.
 *
 * <p>Deliberately a poller and not a transaction-log tailer: it needs no extra infrastructure, it
 * is idempotent, and it can be replaced by CDC (Debezium) later without touching the writers.
 * Consumers must therefore deduplicate on {@code eventId}.
 */
@Component
@ConditionalOnProperty(name = "app.outbox.relay-enabled", havingValue = "true", matchIfMissing = false)
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxEventJpaRepository repository;
    private final IntegrationEventPublisher publisher;
    private final Clock clock;
    private final int batchSize;

    public OutboxRelay(OutboxEventJpaRepository repository,
                IntegrationEventPublisher publisher,
                Clock clock,
                @Value("${app.outbox.batch-size:50}") int batchSize) {
        this.repository = repository;
        this.publisher = publisher;
        this.clock = clock;
        this.batchSize = batchSize;
    }

    @Scheduled(fixedDelayString = "${app.outbox.poll-interval-ms:2000}",
            initialDelayString = "${app.outbox.poll-interval-ms:2000}")
    @Transactional
    public void publishPending() {
        List<OutboxEventEntity> batch = repository.lockUnpublished(PageRequest.of(0, batchSize));
        if (batch.isEmpty()) {
            return;
        }
        for (OutboxEventEntity event : batch) {
            publisher.publish(event.toIntegrationEvent());
            event.markPublished(clock.instant());
        }
        log.debug("Published {} outbox event(s)", batch.size());
    }
}
